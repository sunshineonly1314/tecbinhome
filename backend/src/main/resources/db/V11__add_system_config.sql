-- 系统配置表（通用 key-value 配置，支持动态更新）
CREATE TABLE IF NOT EXISTS system_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    config_key VARCHAR(100) NOT NULL UNIQUE COMMENT '配置键',
    config_value TEXT COMMENT '配置值',
    description VARCHAR(255) COMMENT '配置说明',
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统配置表';

-- 初始化闲鱼购买链接
INSERT INTO system_config (config_key, config_value, description)
VALUES ('purchase_xianyu_url', '', '闲鱼产品售卖链接')
ON DUPLICATE KEY UPDATE updated_at = CURRENT_TIMESTAMP;
