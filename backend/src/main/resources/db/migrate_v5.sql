-- V5 数据库迁移脚本
-- 添加新字段到 verification_keys 表
ALTER TABLE verification_keys ADD COLUMN device_limit INT DEFAULT 2 COMMENT '最大绑定设备数';
ALTER TABLE verification_keys ADD COLUMN last_verify_at TIMESTAMP NULL COMMENT '最后验证时间';
ALTER TABLE verification_keys ADD COLUMN tier VARCHAR(20) DEFAULT 'basic' COMMENT '产品等级';

-- 创建系统通知表
CREATE TABLE IF NOT EXISTS system_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    notification_type VARCHAR(50) NOT NULL,
    title VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    priority INT DEFAULT 0,
    display_style VARCHAR(20) DEFAULT 'dialog',
    target_tier VARCHAR(50) DEFAULT 'all',
    target_version_min VARCHAR(20) DEFAULT NULL,
    target_version_max VARCHAR(20) DEFAULT NULL,
    action_text VARCHAR(50),
    action_url VARCHAR(500),
    action_type VARCHAR(20) DEFAULT 'url',
    start_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_time TIMESTAMP NULL,
    show_once BOOLEAN DEFAULT FALSE,
    show_interval_hours INT DEFAULT 24,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 创建通知记录表
CREATE TABLE IF NOT EXISTS notification_read_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_value VARCHAR(128) NOT NULL,
    device_id VARCHAR(128) NOT NULL,
    notification_id BIGINT NOT NULL,
    shown_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    action_taken VARCHAR(50)
);

-- 创建设备绑定表
CREATE TABLE IF NOT EXISTS key_devices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_id BIGINT NOT NULL,
    key_value VARCHAR(128) NOT NULL,
    device_id VARCHAR(128) NOT NULL,
    device_name VARCHAR(128),
    device_fingerprint VARCHAR(256),
    os_info VARCHAR(128),
    app_version VARCHAR(20),
    first_bind_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_active_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE
);

-- 创建版本配置表
CREATE TABLE IF NOT EXISTS app_version_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    platform VARCHAR(20) NOT NULL,
    min_version VARCHAR(20) NOT NULL,
    latest_version VARCHAR(20) NOT NULL,
    download_url VARCHAR(500) NOT NULL,
    update_message TEXT,
    force_update BOOLEAN DEFAULT FALSE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 创建 nonce 记录表
CREATE TABLE IF NOT EXISTS request_nonce_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nonce VARCHAR(64) NOT NULL,
    key_value VARCHAR(128) NOT NULL,
    used_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 插入默认版本配置
INSERT IGNORE INTO app_version_config (platform, min_version, latest_version, download_url, update_message, force_update) VALUES
('windows', '1.0.0', '1.0.0', 'https://www.tecbinai.com/download/clawdbot-windows.exe', '首个正式版本', FALSE);

-- 插入测试授权码（expires_at=NULL，首次激活时由后端自动设置有效期）
INSERT INTO verification_keys (user_id, key_value, purchase_order_id, status, expires_at, use_count, max_use_count, device_limit, tier, created_at)
VALUES (NULL, 'test-1738300800000-c7d8e9f0', 'CLIENT_DEV_TEST', 'active', NULL, 0, 999, 2, 'basic', NOW())
ON DUPLICATE KEY UPDATE status = 'active';
