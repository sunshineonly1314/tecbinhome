# 模型能力卡片 (Capability Cards) 实现方案

## 架构概述

```
香港 117 (可访问外网)                    上海 253 (数据库)              杭州 90 (Java 后端)
┌──────────────────────┐           ┌──────────────────┐         ┌───────────────────┐
│ Python 脚本 (cron)    │           │ MySQL 8.0        │         │ Spring Boot 2.7   │
│ 每 12h:               │  写入DB   │                  │  读取DB  │                   │
│ 1. 拉 LiteLLM        ├──────────►│ capability_cards │◄────────┤ /api/v1/capability │
│ 2. 拉 OpenRouter     │           │ 表 (MEDIUMTEXT)  │         │ -cards.json        │
│ 3. 合并+签名          │           └──────────────────┘         │ (Caffeine 缓存 1h) │
│ 4. 写入 DB            │                                       └───────────────────┘
└──────────────────────┘                                              ↑
                                                              客户端 GET 请求
                                                              每 24h 拉取
```

**选择此方案的理由**：
- 复用已有 DB 连接模式（upload_xianyu.py 就是从 117 直连 253 DB）
- 不需要在 117 上跑 web server（117 只是跳板机，只有 SSH）
- Java 后端用 Caffeine 内存缓存，性能好
- 部署简单：117 上只需 Python 脚本 + cron

---

## 新增/修改文件清单

### 新建文件 (10 个)

| # | 文件 | 说明 |
|---|------|------|
| 1 | `capability-cards/generate_capability_cards.py` | **核心脚本**：拉取外部数据 → 合并 → 签名 → 写入 DB |
| 2 | `capability-cards/manual-capability-cards.json` | 手动维护的 12 个国内模型卡片 |
| 3 | `capability-cards/generate_keys.py` | Ed25519 密钥对生成工具 |
| 4 | `capability-cards/deploy_to_hk.py` | 部署脚本：上传到 117 服务器 |
| 5 | `backend/.../resources/db/V15__add_capability_cards.sql` | 数据库迁移脚本 |
| 6 | `backend/.../entity/CapabilityCards.java` | 实体类 |
| 7 | `backend/.../mapper/CapabilityCardsMapper.java` | MyBatis-Plus Mapper |
| 8 | `backend/.../service/CapabilityCardsService.java` | 服务层：DB 读取 + Caffeine 缓存 |
| 9 | `backend/.../controller/CapabilityCardsController.java` | REST 端点 |
| 10 | `backend/.../dto/CapabilityCardsRefreshResponse.java` | 手动刷新响应 DTO |

### 修改文件 (2 个)

| # | 文件 | 变更 |
|---|------|------|
| 1 | `backend/.../config/SecurityConfig.java` | 添加 `/api/v1/capability-cards/**` permitAll |
| 2 | `backend/.../resources/application.yml` | 添加 capability-cards admin-token 配置 |

---

## 实现细节

### 一、数据库表

```sql
CREATE TABLE IF NOT EXISTS capability_cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cards_json MEDIUMTEXT NOT NULL COMMENT '完整 capability-cards.json',
    cards_count INT DEFAULT 0 COMMENT '卡片数量',
    published_at DATETIME NOT NULL COMMENT '生成时间',
    source_stats VARCHAR(500) COMMENT '数据源统计 JSON',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模型能力卡片';
```

只保留最新一行（Python 脚本每次 TRUNCATE + INSERT，或 INSERT 后清理旧行）。

### 二、Python 脚本核心逻辑

1. **拉取 LiteLLM**（GitHub raw，30s 超时，2 次重试，mirror 备用）
2. **拉取 OpenRouter**（15s 超时，2 次重试）
3. **读取手动维护 JSON**
4. **LiteLLM 数据转换**：
   - 只保留 `mode == "chat"` 的模型
   - 从 key 提取 provider（按需求 6.5 节映射表）
   - 从 `input_cost_per_token` 推导 text 评分：`≥$10/M→5, ≥$1/M→4, ≥$0.1/M→3, ≥$0.01/M→2, <$0.01→1`
   - code 评分 = text，但名含 "coder"/"code" 则 code = min(text+1, 5)
   - `supports_vision` → vision:3，名含 "vision"/"vl" → vision:4
   - `supports_function_calling` → toolCall:4
5. **OpenRouter 数据转换**：类似逻辑，使用 `pricing.prompt`/`pricing.completion`
6. **合并去重**：key = `provider:modelId`，优先级 手动 > OpenRouter > LiteLLM
7. **推导 strengthTier**：text≥4 或 code≥4 → strong; ≥3 → moderate; else → weak
8. **推导 costTier/costPer1M/region**
9. **Ed25519 签名** `JSON.dumps(cards)`
10. **写入 DB** + 本地备份文件

### 三、Java 后端

**CapabilityCardsService.java**：
- 从 `capability_cards` 表读取最新行的 `cards_json` 字段
- Caffeine 缓存 1 小时（key 固定，只缓存一个值）
- 直接返回原始 JSON 字符串（不解析不修改，节省序列化开销）

**CapabilityCardsController.java**：
- `GET /api/v1/capability-cards.json` — 返回缓存的 JSON，Content-Type: application/json，Cache-Control: public, max-age=3600
- `POST /api/v1/capability-cards/refresh` — 运维接口，Bearer Token 鉴权，清除 Caffeine 缓存强制从 DB 重新读取

**SecurityConfig.java**：
- 在 `permitAll()` 列表中添加 `/api/v1/capability-cards/**`

### 四、Nginx

已有 `/api/` 通配符路由会自动转发到 Java 后端，无需额外配置。

### 五、部署步骤

1. 在 117 服务器上：`pip3 install pymysql cryptography requests`
2. 运行 `generate_keys.py` 生成 Ed25519 密钥对
3. 将私钥设为环境变量：`export OPENCLAWCN_CAPABILITY_CARDS_PRIVATE_KEY=...`
4. 上传脚本到 `/opt/clawdbot/scripts/`
5. 上传手动维护 JSON 到 `/opt/clawdbot/config/`
6. 配置 cron：`0 0,12 * * *`
7. 手动运行一次验证
8. 将公钥交给客户端开发
9. 部署更新后的 Java 后端 JAR 到杭州 90
