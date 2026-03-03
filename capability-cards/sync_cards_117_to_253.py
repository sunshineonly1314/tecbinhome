# -*- coding: utf-8 -*-
"""
同步 capability_cards 数据：117 (HK) -> 253 (上海)

在杭州 90 服务器上定时运行：
  cron: 10 0,12 * * *  (比 117 上的生成脚本晚 10 分钟)

90 服务器能同时访问 117 和 253，所以用它做中转。
"""
import os
import sys
import pymysql
import logging

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s [%(levelname)s] %(message)s',
    datefmt='%Y-%m-%d %H:%M:%S'
)
log = logging.getLogger(__name__)

# 源：HK 117
SRC_HOST = os.environ.get('SRC_DB_HOST', SERVER_HOST)
SRC_PORT = int(os.environ.get('SRC_DB_PORT', '3306'))

# 目标：上海 253（Java 后端读取的 DB）
DST_HOST = os.environ.get('DST_DB_HOST', '106.15.198.253')
DST_PORT = int(os.environ.get('DST_DB_PORT', '3310'))

DB_USER = os.environ.get('DB_USER', 'root')
DB_PASSWORD = os.environ.get('DB_PASSWORD', SERVER_PASSWORD)
DB_NAME = os.environ.get('DB_NAME', 'tecbinai')

if not DB_PASSWORD:
    log.error('DB_PASSWORD environment variable is required. '
              'Set it via: export DB_PASSWORD="your_password"')
    sys.exit(1)


def sync():
    # 1. 从 117 读取最新记录
    log.info('Reading latest card from 117...')
    conn_src = None
    try:
        conn_src = pymysql.connect(
            host=SRC_HOST, port=SRC_PORT,
            user=DB_USER, password=DB_PASSWORD,
            database=DB_NAME, charset='utf8mb4',
            connect_timeout=30, read_timeout=120
        )
        with conn_src.cursor() as cur_src:
            cur_src.execute(
                'SELECT cards_json, cards_count, published_at, source_stats '
                'FROM capability_cards ORDER BY id DESC LIMIT 1'
            )
            row = cur_src.fetchone()
    finally:
        if conn_src:
            conn_src.close()

    if not row:
        log.warning('No data in 117, nothing to sync')
        return

    cards_json, cards_count, published_at, source_stats = row
    log.info(f'Source: cards_count={cards_count}, published_at={published_at}, json_len={len(cards_json)}')

    # 2. 检查 253 是否已有同样的 published_at，如有需要则写入
    log.info('Checking 253 for existing data...')
    conn_dst = None
    try:
        conn_dst = pymysql.connect(
            host=DST_HOST, port=DST_PORT,
            user=DB_USER, password=DB_PASSWORD,
            database=DB_NAME, charset='utf8mb4',
            connect_timeout=30, read_timeout=120
        )
        with conn_dst.cursor() as cur_dst:
            cur_dst.execute(
                'SELECT published_at FROM capability_cards ORDER BY id DESC LIMIT 1'
            )
            dst_row = cur_dst.fetchone()

            if dst_row and str(dst_row[0]) == str(published_at):
                log.info(f'253 already has latest data (published_at={published_at}), skip')
                return

            # 3. 写入 253
            log.info('Writing to 253...')
            cur_dst.execute(
                'INSERT INTO capability_cards (cards_json, cards_count, published_at, source_stats) '
                'VALUES (%s, %s, %s, %s)',
                (cards_json, cards_count, published_at, source_stats)
            )

            # 清理旧数据（只保留最新 3 条）
            cur_dst.execute(
                'DELETE FROM capability_cards '
                'WHERE id NOT IN ('
                '    SELECT id FROM ('
                '        SELECT id FROM capability_cards ORDER BY created_at DESC LIMIT 3'
                '    ) AS keep'
                ')'
            )

            conn_dst.commit()
            cur_dst.execute('SELECT COUNT(*) FROM capability_cards')
            total = cur_dst.fetchone()[0]

        log.info(f'Synced to 253 OK! cards_count={cards_count}, total_rows={total}')
    except Exception:
        if conn_dst:
            conn_dst.rollback()
        raise
    finally:
        if conn_dst:
            conn_dst.close()


if __name__ == '__main__':
    try:
        sync()
    except Exception:
        log.exception('Sync failed')
        sys.exit(1)
