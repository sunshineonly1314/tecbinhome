-- V8: 添加客户端反馈表
-- 用于存储来自 ClawdBot 客户端的反馈数据

CREATE TABLE IF NOT EXISTS client_feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '服务端自增ID',
    client_id VARCHAR(64) NOT NULL COMMENT '客户端生成的反馈ID',
    device_id VARCHAR(128) NOT NULL COMMENT '设备ID',
    type ENUM('suggestion', 'bug') NOT NULL DEFAULT 'suggestion' COMMENT '反馈类型',
    content TEXT NOT NULL COMMENT '反馈内容',
    contact VARCHAR(200) COMMENT '联系方式',
    attachments MEDIUMTEXT COMMENT '附件JSON数组（Base64图片）',
    app_version VARCHAR(20) COMMENT 'ClawdBot版本号',
    platform VARCHAR(50) COMMENT '操作系统平台',
    page VARCHAR(50) COMMENT '来源页面',
    user_agent VARCHAR(512) COMMENT 'User Agent',
    ip_address VARCHAR(64) COMMENT 'IP地址',
    status ENUM('pending', 'processed', 'ignored') DEFAULT 'pending' COMMENT '状态',
    admin_note TEXT COMMENT '管理员备注',
    client_created_at TIMESTAMP COMMENT '客户端创建时间',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '服务端创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    
    UNIQUE KEY uk_client_id (client_id),
    INDEX idx_device_id (device_id),
    INDEX idx_type (type),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='客户端反馈表';
