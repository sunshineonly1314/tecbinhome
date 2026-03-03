-- 模型能力卡片数据表
-- Python 定时脚本（香港 117）拉取外部数据后写入此表
-- Java 后端（杭州 90）从此表读取并返回给客户端
CREATE TABLE IF NOT EXISTS capability_cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cards_json MEDIUMTEXT NOT NULL COMMENT '完整 capability-cards.json（含 version/publishedAt/cards/signature）',
    cards_count INT DEFAULT 0 COMMENT '卡片数量',
    published_at DATETIME NOT NULL COMMENT '生成时间',
    source_stats VARCHAR(500) COMMENT '数据源统计（如 litellm:387,openrouter:412,manual:24,merged:423）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模型能力卡片';
