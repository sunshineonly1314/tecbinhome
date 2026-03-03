-- ClawdBot 日志上报运维中心 - 建表 SQL
-- 创建时间：2026-02-21

CREATE TABLE IF NOT EXISTS log_reports (
    -- 主键：客户端生成的报告 ID
    id              VARCHAR(64)     NOT NULL PRIMARY KEY,

    -- 工单码：6位唯一码，用户查询用
    ticket_code     VARCHAR(6)      NOT NULL,

    -- 设备标识：用于频率限制
    device_id       VARCHAR(128)    NOT NULL,

    -- 用户描述的问题现象
    description     TEXT            NOT NULL,

    -- 报告状态：pending/analyzing/replied/closed
    status          VARCHAR(20)     NOT NULL DEFAULT 'pending',

    -- 运维回复内容（未回复时为 NULL）
    reply_content   TEXT            NULL,

    -- 回复时间
    replied_at      DATETIME        NULL,

    -- 设备/环境上下文信息（JSON 格式）
    context_json    JSON            NOT NULL,

    -- 压缩日志文件的存储路径
    log_entries_path VARCHAR(255)   NOT NULL COMMENT '压缩日志文件路径（gzip）',

    -- 附件文件路径列表（JSON 数组）
    attachments_json JSON           NULL COMMENT '附件文件路径数组',

    -- 时间字段
    created_at      DATETIME        NOT NULL,
    updated_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    -- 索引
    UNIQUE INDEX    idx_ticket_code (ticket_code),
    INDEX           idx_device_id (device_id),
    INDEX           idx_status (status),
    INDEX           idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
