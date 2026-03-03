# -*- coding: utf-8 -*-
"""
模型能力卡片生成脚本

在香港服务器 (119.28.129.215) 上定时运行：
  cron: 0 0,12 * * *

功能：
1. 拉取 LiteLLM (GitHub) 模型数据
2. 拉取 OpenRouter API 模型数据
3. 读取手动维护的国内模型卡片
4. 合并 → 评分推导 → strengthTier → Ed25519 签名
5. 写入数据库 capability_cards 表

依赖：pip3 install pymysql requests cryptography
"""

import json
import os
import re
import sys
import time
import logging
import base64
from datetime import datetime, timezone
from collections import OrderedDict

import requests
import pymysql

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

# ============================================================
# 配置
# ============================================================

# 数据库配置 — HK 117 本地 MySQL（脚本在 117 上运行）
# 杭州 90 上的 sync_cards_117_to_253.py 会把数据中转同步到 253（Java 后端读取的 DB）
DB_HOST = os.environ.get('DB_HOST', SERVER_HOST)
try:
    DB_PORT = int(os.environ.get('DB_PORT', '3306'))
except ValueError:
    raise ValueError(f"DB_PORT must be a number, got: {os.environ.get('DB_PORT')}")
DB_USER = os.environ.get('DB_USER', 'root')
DB_PASSWORD = os.environ.get('DB_PASSWORD', SERVER_PASSWORD)
DB_NAME = os.environ.get('DB_NAME', 'tecbinai')

LITELLM_URL = 'https://raw.githubusercontent.com/BerriAI/litellm/main/model_prices_and_context_window.json'
LITELLM_MIRRORS = [
    'https://mirror.ghproxy.com/https://raw.githubusercontent.com/BerriAI/litellm/main/model_prices_and_context_window.json',
    'https://raw.gitmirror.com/BerriAI/litellm/main/model_prices_and_context_window.json',
]
LITELLM_TIMEOUT = 30

OPENROUTER_URL = 'https://openrouter.ai/api/v1/models'
OPENROUTER_TIMEOUT = 15

# 手动维护卡片路径：
# 部署后脚本在 /opt/clawdbot/scripts/，手动卡片在 /opt/clawdbot/config/
# 本地开发时两者在同目录
_script_dir = os.path.dirname(os.path.abspath(__file__))
_deployed_path = '/opt/clawdbot/config/manual-capability-cards.json'
_local_path = os.path.join(_script_dir, 'manual-capability-cards.json')
MANUAL_CARDS_PATH = os.environ.get(
    'MANUAL_CARDS_PATH',
    _deployed_path if os.path.exists(_deployed_path) else _local_path
)

# 本地备份路径
BACKUP_DIR = os.environ.get('BACKUP_DIR', '/opt/clawdbot/data')

# Ed25519 私钥（Base64 编码的 DER/PKCS#8 格式），可选
PRIVATE_KEY_B64 = os.environ.get('OPENCLAWCN_CAPABILITY_CARDS_PRIVATE_KEY', '')

MAX_RETRIES = 2

# 日志
logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s',
    datefmt='%Y-%m-%d %H:%M:%S'
)
log = logging.getLogger(__name__)

# ============================================================
# Provider ID 映射（需求文档 6.5 节）
# ============================================================

PROVIDER_PREFIX_MAP = [
    # (prefix_list, our_provider_id)
    (['deepseek/'], 'deepseek'),
    (['openai/', 'gpt-', 'o1-', 'o3-', 'o4-'], 'openai'),
    (['anthropic/', 'claude-'], 'anthropic'),
    (['google/', 'gemini-', 'gemini/'], 'google'),
    (['qwen/', 'alibaba/'], 'qwen'),
    (['zhipu/', 'glm-'], 'zhipu'),
    (['moonshot/', 'moonshotai/', 'kimi-'], 'moonshot'),
    (['minimax/'], 'minimax'),
    (['doubao/', 'bytedance/'], 'doubao'),
    (['mistral/'], 'mistral'),
    (['meta-llama/', 'llama-'], 'meta'),
    (['z-ai/'], 'zhipu'),
    (['stepfun/'], 'stepfun'),
    (['cohere/'], 'cohere'),
    (['together_ai/', 'together/'], 'together'),
    (['groq/'], 'groq'),
    (['perplexity/'], 'perplexity'),
    (['fireworks_ai/'], 'fireworks'),
    (['siliconflow/'], 'siliconflow'),
]

DOMESTIC_PROVIDERS = {
    'deepseek', 'qwen', 'zhipu', 'moonshot', 'minimax',
    'doubao', 'siliconflow', 'baichuan', 'kimi-coding', 'stepfun'
}

# 模型名中包含这些词的，跳过（使用词边界匹配，避免 "latest" 误匹配 "test"）
# 注意：不包含 'preview'，因为很多正式模型名含 preview（如 gpt-4o-2024-05-13-preview）
SKIP_PATTERN = re.compile(r'(?:^|[-_/])(?:test|deprecated|legacy|sample)(?:[-_/]|$)', re.IGNORECASE)

# ============================================================
# 数据拉取
# ============================================================


def fetch_with_retry(url, timeout, retries=MAX_RETRIES, mirrors=None):
    """带重试和镜像备用的 HTTP GET"""
    urls_to_try = [url] + (mirrors or [])
    last_err = None

    for u in urls_to_try:
        for attempt in range(retries + 1):
            try:
                log.info(f'Fetching {u} (attempt {attempt + 1})')
                resp = requests.get(u, timeout=timeout)
                resp.raise_for_status()
                return resp
            except Exception as e:
                last_err = e
                log.warning(f'Failed: {e}')
                if attempt < retries:
                    time.sleep(2 ** attempt)

    log.error(f'All attempts failed for {url}: {last_err}')
    return None


def fetch_litellm():
    """拉取 LiteLLM 模型数据"""
    resp = fetch_with_retry(LITELLM_URL, LITELLM_TIMEOUT, mirrors=LITELLM_MIRRORS)
    if resp is None:
        return {}
    try:
        data = resp.json()
        log.info(f'LiteLLM: loaded {len(data)} entries')
        return data
    except Exception as e:
        log.error(f'LiteLLM JSON parse error: {e}')
        return {}


def fetch_openrouter():
    """拉取 OpenRouter 模型列表"""
    resp = fetch_with_retry(OPENROUTER_URL, OPENROUTER_TIMEOUT)
    if resp is None:
        return []
    try:
        data = resp.json()
        models = data.get('data', [])
        log.info(f'OpenRouter: loaded {len(models)} models')
        return models
    except Exception as e:
        log.error(f'OpenRouter JSON parse error: {e}')
        return []


def load_manual_cards():
    """读取手动维护的卡片"""
    if not os.path.exists(MANUAL_CARDS_PATH):
        log.warning(f'Manual cards file not found: {MANUAL_CARDS_PATH}')
        return []
    try:
        with open(MANUAL_CARDS_PATH, 'r', encoding='utf-8') as f:
            cards = json.load(f)
        log.info(f'Manual cards: loaded {len(cards)} cards')
        return cards
    except Exception as e:
        log.error(f'Failed to load manual cards: {e}')
        return []


# ============================================================
# Provider / ModelId 解析
# ============================================================


def parse_provider_model(raw_key):
    """
    从外部数据源的 key 解析出 (provider, modelId)
    例如:
      'deepseek/deepseek-chat' → ('deepseek', 'deepseek-chat')
      'gpt-4o' → ('openai', 'gpt-4o')
    """
    for prefixes, provider_id in PROVIDER_PREFIX_MAP:
        for prefix in prefixes:
            if raw_key.startswith(prefix):
                model_id = raw_key[len(prefix):]
                if '/' in prefix:
                    # e.g. 'deepseek/' → modelId is the rest
                    return provider_id, model_id
                else:
                    # e.g. 'gpt-' → modelId is the full key
                    return provider_id, raw_key

    # 尝试按 '/' 分割
    if '/' in raw_key:
        parts = raw_key.split('/', 1)
        return parts[0].lower(), parts[1]

    return 'unknown', raw_key


_PRESERVE_UPPER = {'gpt', 'vl', 'glm', 'llm', 'yi', 'qwq', 'qwen', 'ai'}

def make_display_name(provider, model_id):
    """生成用户友好的展示名"""
    parts = model_id.replace('-', ' ').replace('_', ' ').split()
    return ' '.join(p.upper() if p.lower() in _PRESERVE_UPPER else p.capitalize() for p in parts)


def should_skip_model(raw_key, entry):
    """判断是否应跳过此模型"""
    if not isinstance(entry, dict):
        return True
    # 跳过非 chat 模型
    mode = entry.get('mode', 'chat')
    if mode not in ('chat', 'completion'):
        return True
    # 跳过含跳过关键词的（词边界匹配，避免误杀）
    if SKIP_PATTERN.search(raw_key):
        return True
    return False


# ============================================================
# 评分推导（需求文档 6.4 节）
# ============================================================


def cost_per_1m(input_cost, output_cost):
    """计算每百万 token 的美元均价"""
    ic = input_cost or 0
    oc = output_cost or 0
    return (ic + oc) / 2 * 1_000_000


def derive_text_score(input_cost_per_token):
    """从 input 定价推导 text 评分"""
    if input_cost_per_token is None or input_cost_per_token <= 0:
        return 1
    cost_1m = input_cost_per_token * 1_000_000
    if cost_1m >= 10:
        return 5
    elif cost_1m >= 1:
        return 4
    elif cost_1m >= 0.1:
        return 3
    elif cost_1m >= 0.01:
        return 2
    else:
        return 1


def derive_capabilities(raw_key, entry):
    """从 LiteLLM 数据推导 capabilities"""
    caps = OrderedDict()

    input_cost = entry.get('input_cost_per_token')
    output_cost = entry.get('output_cost_per_token')

    text = derive_text_score(input_cost)
    caps['text'] = text

    # code 评分
    code = text
    lower_key = raw_key.lower()
    if any(kw in lower_key for kw in ['coder', 'code', 'coding']):
        code = min(text + 1, 5)
    if 'deepseek' in lower_key and 'lite' not in lower_key:
        code = max(code, 4)
    caps['code'] = code

    # vision
    if entry.get('supports_vision'):
        if any(kw in lower_key for kw in ['vision', '-vl', '4o']):
            caps['vision'] = 4
        else:
            caps['vision'] = 3

    # toolCall
    if entry.get('supports_function_calling'):
        caps['toolCall'] = 4

    return caps


def derive_capabilities_openrouter(model):
    """从 OpenRouter 数据推导 capabilities"""
    caps = OrderedDict()

    pricing = model.get('pricing', {})
    prompt_cost = pricing.get('prompt')

    # 转换为 per-token（OpenRouter 返回 cost-per-token 字符串，如 "0.000003"）
    try:
        input_cost_per_token = float(prompt_cost) if prompt_cost else None
    except (ValueError, TypeError):
        input_cost_per_token = None

    text = derive_text_score(input_cost_per_token)
    caps['text'] = text

    # code
    code = text
    model_id = model.get('id', '').lower()
    if any(kw in model_id for kw in ['coder', 'code', 'coding']):
        code = min(text + 1, 5)
    if 'deepseek' in model_id and 'lite' not in model_id:
        code = max(code, 4)
    caps['code'] = code

    # vision
    arch = model.get('architecture', {})
    modality = arch.get('modality', '')
    if 'image' in modality:
        caps['vision'] = 4 if 'vision' in model_id or '-vl' in model_id else 3

    # toolCall — OpenRouter 没有直接标记，但主流 chat 模型大多支持
    # 通过定价和已知厂商推断：定价 >= $1/M 的 chat 模型通常支持 function calling
    if text >= 4:
        caps['toolCall'] = 4

    return caps


# ============================================================
# strengthTier / costTier / region 推导
# ============================================================


def derive_strength_tier(caps):
    """推导 strengthTier"""
    text = caps.get('text', 0)
    code = caps.get('code', 0)
    if text >= 4 or code >= 4:
        return 'strong'
    elif text >= 3 or code >= 3:
        return 'moderate'
    else:
        return 'weak'


def derive_cost_tier(cost_1m):
    """推导 costTier"""
    if cost_1m >= 10:
        return 'premium'
    elif cost_1m > 0:
        return 'standard'
    else:
        return 'free'


def derive_region(provider):
    """推导 region"""
    return 'domestic' if provider in DOMESTIC_PROVIDERS else 'international'


# ============================================================
# 卡片构建
# ============================================================


def build_card_from_litellm(raw_key, entry):
    """从 LiteLLM 条目构建一张卡片"""
    provider, model_id = parse_provider_model(raw_key)
    caps = derive_capabilities(raw_key, entry)

    input_cost = entry.get('input_cost_per_token', 0) or 0
    output_cost = entry.get('output_cost_per_token', 0) or 0
    c1m = round(cost_per_1m(input_cost, output_cost), 2)

    card = OrderedDict()
    card['provider'] = provider
    card['modelId'] = model_id
    card['displayName'] = make_display_name(provider, model_id)
    card['capabilities'] = caps
    card['modelType'] = 'chat'
    card['region'] = derive_region(provider)
    card['costTier'] = derive_cost_tier(c1m)
    card['costPer1M'] = c1m
    card['strengthTier'] = derive_strength_tier(caps)

    max_input = entry.get('max_input_tokens')
    max_tokens = entry.get('max_tokens')
    ctx = max_input or max_tokens
    if ctx:
        card['maxContextTokens'] = ctx

    return card


def build_card_from_openrouter(model):
    """从 OpenRouter 模型条目构建一张卡片"""
    raw_id = model.get('id', '')
    provider, model_id = parse_provider_model(raw_id)
    caps = derive_capabilities_openrouter(model)

    pricing = model.get('pricing', {})
    try:
        input_cost = float(pricing.get('prompt', 0) or 0)
        output_cost = float(pricing.get('completion', 0) or 0)
    except (ValueError, TypeError):
        input_cost, output_cost = 0, 0
    c1m = round(cost_per_1m(input_cost, output_cost), 2)

    card = OrderedDict()
    card['provider'] = provider
    card['modelId'] = model_id
    card['displayName'] = model.get('name', make_display_name(provider, model_id))
    card['capabilities'] = caps
    card['modelType'] = 'chat'
    card['region'] = derive_region(provider)
    card['costTier'] = derive_cost_tier(c1m)
    card['costPer1M'] = c1m
    card['strengthTier'] = derive_strength_tier(caps)

    ctx = model.get('context_length')
    if ctx:
        card['maxContextTokens'] = ctx

    return card


# ============================================================
# 合并
# ============================================================


def card_key(card):
    """卡片唯一键"""
    return f"{card['provider']}:{card['modelId']}"


def merge_cards(litellm_data, openrouter_models, manual_cards):
    """
    合并三个数据源，优先级：手动 > OpenRouter > LiteLLM
    返回 (cards_list, source_stats)
    """
    merged = OrderedDict()  # key -> card
    stats = {'litellm': 0, 'openrouter': 0, 'manual': 0}

    # 1. LiteLLM（最低优先级）
    for raw_key, entry in litellm_data.items():
        if should_skip_model(raw_key, entry):
            continue
        try:
            card = build_card_from_litellm(raw_key, entry)
            if card['provider'] == 'unknown':
                continue
            k = card_key(card)
            merged[k] = card
            stats['litellm'] += 1
        except Exception as e:
            log.debug(f'Skip LiteLLM entry {raw_key}: {e}')

    # 2. OpenRouter（覆盖 LiteLLM）
    for model in openrouter_models:
        raw_id = model.get('id', '')
        # 只保留 text 模型
        arch = model.get('architecture', {})
        modality = arch.get('modality', '')
        if modality and 'text' not in modality:
            continue
        try:
            card = build_card_from_openrouter(model)
            if card['provider'] == 'unknown':
                continue
            k = card_key(card)
            merged[k] = card
            stats['openrouter'] += 1
        except Exception as e:
            log.debug(f'Skip OpenRouter model {raw_id}: {e}')

    # 3. 手动卡片（最高优先级，覆盖一切）
    for card in manual_cards:
        try:
            k = card_key(card)
        except (KeyError, TypeError) as e:
            log.warning(f'Skipping malformed manual card: {e}')
            continue
        # 确保 key 顺序一致
        ordered_card = OrderedDict()
        for field in ['provider', 'modelId', 'displayName', 'aliases',
                       'capabilities', 'modelType', 'region', 'costTier',
                       'costPer1M', 'strengthTier', 'maxContextTokens',
                       'languages', 'tags']:
            if field in card:
                ordered_card[field] = card[field]
        merged[k] = ordered_card
        stats['manual'] += 1

    cards = list(merged.values())
    stats['merged'] = len(cards)
    return cards, stats


# ============================================================
# Ed25519 签名
# ============================================================


def sign_cards(cards, private_key_b64):
    """Ed25519 签名 cards 数组"""
    if not private_key_b64:
        return ''

    try:
        from cryptography.hazmat.primitives import serialization
        from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

        private_key_der = base64.b64decode(private_key_b64)
        private_key = serialization.load_der_private_key(private_key_der, password=None)

        canonical = json.dumps(cards, ensure_ascii=False, separators=(',', ':'))
        signature = private_key.sign(canonical.encode('utf-8'))
        sig_b64 = base64.b64encode(signature).decode('ascii')

        log.info(f'Ed25519 signature generated ({len(sig_b64)} chars)')
        return sig_b64
    except ImportError:
        log.warning('cryptography library not installed, skipping signature')
        return ''
    except Exception as e:
        log.error(f'Ed25519 signing failed: {e}')
        return ''


# ============================================================
# 数据库写入
# ============================================================


def write_to_db(full_json, cards_count, published_at, source_stats_str):
    """写入 capability_cards 表"""
    conn = None
    try:
        conn = pymysql.connect(
            host=DB_HOST, port=DB_PORT,
            user=DB_USER, password=DB_PASSWORD,
            database=DB_NAME, charset='utf8mb4',
            connect_timeout=15, read_timeout=60
        )
        with conn.cursor() as cur:
            # 插入新行
            cur.execute(
                '''INSERT INTO capability_cards (cards_json, cards_count, published_at, source_stats)
                   VALUES (%s, %s, %s, %s)''',
                (full_json, cards_count, published_at, source_stats_str)
            )

            # 清理旧数据（只保留最新 3 条）
            cur.execute(
                '''DELETE FROM capability_cards
                   WHERE id NOT IN (
                       SELECT id FROM (
                           SELECT id FROM capability_cards ORDER BY created_at DESC LIMIT 3
                       ) AS keep
                   )'''
            )

        conn.commit()
        log.info(f'Written to DB: {cards_count} cards')
    except Exception:
        if conn:
            conn.rollback()
        raise
    finally:
        if conn:
            conn.close()


# ============================================================
# 主流程
# ============================================================


def main():
    if not DB_PASSWORD:
        log.error('DB_PASSWORD environment variable is required. '
                  'Set it via: export DB_PASSWORD="your_password"')
        sys.exit(1)

    start_time = time.time()
    log.info('=' * 60)
    log.info('Capability Cards Generator - Start')
    log.info(f'Manual cards path: {MANUAL_CARDS_PATH} (exists={os.path.exists(MANUAL_CARDS_PATH)})')
    log.info('=' * 60)

    # 1. 拉取数据源
    litellm_data = fetch_litellm()
    openrouter_models = fetch_openrouter()
    manual_cards = load_manual_cards()

    # 至少需要手动卡片或一个外部数据源
    if not litellm_data and not openrouter_models and not manual_cards:
        log.error('All data sources failed and no manual cards. Aborting (preserving last valid data).')
        sys.exit(1)

    # 2. 合并
    cards, stats = merge_cards(litellm_data, openrouter_models, manual_cards)
    log.info(f'Merged cards: {len(cards)} (litellm={stats["litellm"]}, '
             f'openrouter={stats["openrouter"]}, manual={stats["manual"]})')

    if not cards:
        log.error('No cards generated. Aborting.')
        sys.exit(1)

    # 3. 签名
    signature = sign_cards(cards, PRIVATE_KEY_B64)

    # 4. 构建完整 JSON
    now_utc = datetime.now(timezone.utc)
    published_at_iso = now_utc.strftime('%Y-%m-%dT%H:%M:%S.000Z')  # JSON 输出用 ISO 格式
    published_at_db = now_utc.strftime('%Y-%m-%d %H:%M:%S')         # DB 写入用 MySQL 格式
    payload = OrderedDict()
    payload['version'] = 2
    payload['publishedAt'] = published_at_iso
    payload['cards'] = cards
    payload['signature'] = signature

    full_json = json.dumps(payload, ensure_ascii=False, separators=(',', ':'))
    log.info(f'JSON size: {len(full_json)} bytes')

    # 5. 写入数据库
    source_stats_str = json.dumps(stats, ensure_ascii=False)
    db_ok = True
    try:
        write_to_db(full_json, len(cards), published_at_db, source_stats_str)
    except Exception as e:
        log.error(f'DB write failed: {e}')
        db_ok = False
        # 不立即 exit，先尝试写本地备份

    # 6. 本地备份
    try:
        os.makedirs(BACKUP_DIR, exist_ok=True)
        backup_path = os.path.join(BACKUP_DIR, 'capability-cards.json')
        with open(backup_path, 'w', encoding='utf-8') as f:
            json.dump(payload, f, ensure_ascii=False, indent=2)
        log.info(f'Backup saved to {backup_path}')
    except Exception as e:
        log.warning(f'Backup save failed: {e}')

    elapsed = time.time() - start_time
    log.info(f'Done in {elapsed:.1f}s — {len(cards)} cards generated')
    log.info(f'Source stats: {stats}')
    log.info(f'Strength tiers: '
             f'strong={sum(1 for c in cards if c.get("strengthTier") == "strong")}, '
             f'moderate={sum(1 for c in cards if c.get("strengthTier") == "moderate")}, '
             f'weak={sum(1 for c in cards if c.get("strengthTier") == "weak")}')

    if not db_ok:
        sys.exit(2)  # 部分失败：数据生成成功但 DB 写入失败


if __name__ == '__main__':
    main()
