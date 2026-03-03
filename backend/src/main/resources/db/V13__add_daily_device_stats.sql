-- 每日设备活跃统计快照表

CREATE TABLE IF NOT EXISTS daily_device_stats (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    stat_date DATE NOT NULL UNIQUE COMMENT '统计日期',
    dau INT NOT NULL DEFAULT 0 COMMENT '当日活跃设备数',
    mau INT NOT NULL DEFAULT 0 COMMENT '近30天活跃设备数',
    total_devices INT NOT NULL DEFAULT 0 COMMENT '总绑定设备数（isActive=true）',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_stat_date (stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='每日设备活跃统计快照';
