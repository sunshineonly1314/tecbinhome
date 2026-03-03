-- =====================================================
-- 同步状态表（用于存储增量同步的版本号等信息）
-- =====================================================
CREATE TABLE IF NOT EXISTS `sync_state` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `sync_type` VARCHAR(50) NOT NULL COMMENT '同步类型标识（如: skills_proxy）',
    `last_version` BIGINT DEFAULT NULL COMMENT '上次同步的版本号',
    `last_sync_time` DATETIME DEFAULT NULL COMMENT '上次同步时间',
    `last_sync_count` INT DEFAULT 0 COMMENT '上次同步的记录数',
    `status` VARCHAR(20) DEFAULT 'INIT' COMMENT '同步状态: INIT, SUCCESS, FAILED, IN_PROGRESS',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注信息',
    `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sync_type` (`sync_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='同步状态表';

-- 初始化 skills_proxy 同步状态记录
INSERT INTO `sync_state` (`sync_type`, `status`, `remark`) 
VALUES ('skills_proxy', 'INIT', '初始化记录')
ON DUPLICATE KEY UPDATE `updated_at` = NOW();
