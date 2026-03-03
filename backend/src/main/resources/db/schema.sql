-- Tecbinai 增量数据库更新脚本
-- 此脚本在应用启动时自动执行，使用 CREATE TABLE IF NOT EXISTS 确保幂等

-- 用户反馈表
CREATE TABLE IF NOT EXISTS feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    content TEXT NOT NULL COMMENT '反馈内容',
    contact VARCHAR(200) COMMENT '联系方式',
    page VARCHAR(50) COMMENT '来源页面',
    ip_address VARCHAR(64) COMMENT 'IP 地址',
    user_agent VARCHAR(512) COMMENT 'User Agent',
    status ENUM('pending', 'processed', 'ignored') DEFAULT 'pending' COMMENT '状态',
    admin_note TEXT COMMENT '管理员备注',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_feedback_status (status),
    INDEX idx_feedback_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户反馈表';

-- V4: 为 verification_keys 表添加使用次数字段（如果不存在）
-- 每个秘钥最多只能使用 2 次
SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'tecbinai' AND TABLE_NAME = 'verification_keys' AND COLUMN_NAME = 'use_count');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE verification_keys ADD COLUMN use_count INT DEFAULT 0', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = 'tecbinai' AND TABLE_NAME = 'verification_keys' AND COLUMN_NAME = 'max_use_count');
SET @sql = IF(@col_exists = 0, 'ALTER TABLE verification_keys ADD COLUMN max_use_count INT DEFAULT 2', 'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
