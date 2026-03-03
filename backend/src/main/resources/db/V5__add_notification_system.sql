-- ================================================
-- V5 迁移脚本：系统通知和License增强
-- 用于客户端通知推送、新功能推广、续费提醒、设备绑定管理
-- ================================================

-- 1. 系统通知配置表
CREATE TABLE IF NOT EXISTS system_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    
    -- 通知基本信息
    notification_type ENUM('new_feature', 'renewal', 'upgrade', 'announcement', 'maintenance', 'force_update') 
        NOT NULL COMMENT '通知类型',
    title VARCHAR(100) NOT NULL COMMENT '标题',
    content TEXT NOT NULL COMMENT '内容(支持简单格式)',
    
    -- 展示控制
    priority INT DEFAULT 0 COMMENT '优先级(数字越大越优先)',
    display_style ENUM('dialog', 'banner', 'toast') DEFAULT 'dialog' COMMENT '展示样式',
    
    -- 目标受众
    target_tier VARCHAR(50) DEFAULT 'all' COMMENT '目标等级: all/basic/test 等，多个用逗号分隔',
    target_version_min VARCHAR(20) DEFAULT NULL COMMENT '最低客户端版本(可选)',
    target_version_max VARCHAR(20) DEFAULT NULL COMMENT '最高客户端版本(可选)',
    
    -- 行动按钮
    action_text VARCHAR(50) COMMENT '按钮文字: 立即购买/立即续费/查看详情',
    action_url VARCHAR(500) COMMENT '按钮链接',
    action_type ENUM('url', 'in_app', 'close') DEFAULT 'url' COMMENT '按钮行为',
    
    -- 时间控制
    start_time TIMESTAMP NOT NULL COMMENT '开始展示时间',
    end_time TIMESTAMP NULL COMMENT '结束展示时间(NULL=永久)',
    
    -- 展示频率控制
    show_once BOOLEAN DEFAULT FALSE COMMENT '是否只展示一次',
    show_interval_hours INT DEFAULT 24 COMMENT '重复展示间隔(小时)',
    
    -- 状态
    is_active BOOLEAN DEFAULT TRUE COMMENT '是否启用',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    INDEX idx_active_time (is_active, start_time, end_time),
    INDEX idx_type (notification_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统通知配置表';

-- 2. 通知展示记录表
CREATE TABLE IF NOT EXISTS notification_read_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_value VARCHAR(128) NOT NULL COMMENT '用户的key',
    device_id VARCHAR(128) NOT NULL COMMENT '设备ID',
    notification_id BIGINT NOT NULL COMMENT '通知ID',
    shown_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '展示时间',
    action_taken VARCHAR(50) COMMENT '用户行为: clicked/dismissed/closed',
    
    UNIQUE KEY uk_key_device_notif (key_value, device_id, notification_id),
    INDEX idx_key_device (key_value, device_id),
    FOREIGN KEY (notification_id) REFERENCES system_notifications(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通知展示记录';

-- 3. 设备绑定表（支持多设备绑定）
CREATE TABLE IF NOT EXISTS key_devices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_id BIGINT NOT NULL COMMENT '关联的verification_keys.id',
    key_value VARCHAR(128) NOT NULL COMMENT '授权码（冗余便于查询）',
    device_id VARCHAR(128) NOT NULL COMMENT '设备唯一标识',
    device_name VARCHAR(128) COMMENT '设备名称',
    device_fingerprint VARCHAR(256) COMMENT '设备指纹详情',
    os_info VARCHAR(128) COMMENT '操作系统信息',
    app_version VARCHAR(20) COMMENT '客户端版本',
    first_bind_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '首次绑定时间',
    last_active_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '最后活跃时间',
    is_active BOOLEAN DEFAULT TRUE COMMENT '是否有效（解绑后置为false）',
    
    UNIQUE KEY uk_key_device (key_id, device_id),
    INDEX idx_key_value (key_value),
    INDEX idx_device_id (device_id),
    FOREIGN KEY (key_id) REFERENCES verification_keys(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='授权码设备绑定表';

-- 4. 扩展 verification_keys 表
ALTER TABLE verification_keys 
ADD COLUMN device_limit INT DEFAULT 2 COMMENT '最大绑定设备数' AFTER max_use_count,
ADD COLUMN last_verify_at TIMESTAMP NULL COMMENT '最后验证时间' AFTER device_limit,
ADD COLUMN tier VARCHAR(20) DEFAULT 'basic' COMMENT '产品等级: basic/test' AFTER last_verify_at;

-- 5. 应用版本配置表（用于强制更新检查）
CREATE TABLE IF NOT EXISTS app_version_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    platform VARCHAR(20) NOT NULL COMMENT '平台: windows/mac/linux',
    min_version VARCHAR(20) NOT NULL COMMENT '最低支持版本',
    latest_version VARCHAR(20) NOT NULL COMMENT '最新版本',
    download_url VARCHAR(500) NOT NULL COMMENT '下载地址',
    update_message TEXT COMMENT '更新说明',
    force_update BOOLEAN DEFAULT FALSE COMMENT '是否强制更新',
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    UNIQUE KEY uk_platform (platform)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='应用版本配置表';

-- 6. 请求签名 nonce 记录表（防重放）
CREATE TABLE IF NOT EXISTS request_nonce_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nonce VARCHAR(64) NOT NULL COMMENT '随机数',
    key_value VARCHAR(128) NOT NULL COMMENT '关联的授权码',
    used_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '使用时间',
    
    UNIQUE KEY uk_nonce (nonce),
    INDEX idx_used_at (used_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='请求nonce记录（防重放）';

-- 7. 插入默认版本配置
INSERT INTO app_version_config (platform, min_version, latest_version, download_url, update_message, force_update) VALUES
('windows', '1.0.0', '1.0.0', 'https://www.tecbinai.com/download/clawdbot-windows.exe', '首个正式版本', FALSE);

-- 8. 插入欢迎通知
INSERT INTO system_notifications 
(notification_type, title, content, target_tier, action_text, action_url, action_type, start_time, show_once, priority) 
VALUES 
('announcement', 
 '欢迎使用 Clawdbot', 
 '感谢您使用 Clawdbot 汉化版！\n\n如有问题或建议，欢迎联系我们。\n\n祝您使用愉快！',
 'all',
 '我知道了',
 NULL,
 'close',
 NOW(),
 TRUE,
 1);

-- 9. 定时清理过期 nonce 的事件（每小时清理24小时前的记录）
-- 注意：需要在 MySQL 中开启 event_scheduler
-- SET GLOBAL event_scheduler = ON;
-- CREATE EVENT IF NOT EXISTS clean_expired_nonce
-- ON SCHEDULE EVERY 1 HOUR
-- DO DELETE FROM request_nonce_log WHERE used_at < DATE_SUB(NOW(), INTERVAL 24 HOUR);
