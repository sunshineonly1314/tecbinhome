-- V18: 多版本产品体系 & 激活码升级支持
-- 支持 pro 版本、升级码、扩展包

-- 1. verification_keys 表新增字段
ALTER TABLE verification_keys ADD COLUMN key_type VARCHAR(20) DEFAULT 'license'
  COMMENT '激活码类型: license(版本码)/upgrade(升级码)/addon(扩展包码)';

ALTER TABLE verification_keys ADD COLUMN upgrade_from_tier VARCHAR(20) NULL
  COMMENT '升级码专用：源版本(如basic)';

ALTER TABLE verification_keys ADD COLUMN upgrade_to_tier VARCHAR(20) NULL
  COMMENT '升级码专用：目标版本(如pro)';

ALTER TABLE verification_keys ADD COLUMN parent_key_id BIGINT NULL
  COMMENT '升级码/扩展包激活后关联到的主激活码ID';

ALTER TABLE verification_keys ADD COLUMN addon_type VARCHAR(50) NULL
  COMMENT '扩展包类型: skills_premium/skills_s1/skills_s2';

-- 2. status ENUM 扩展（新增 exhausted 状态，用于升级码用完后标记）
ALTER TABLE verification_keys
  MODIFY COLUMN status VARCHAR(20) DEFAULT 'active'
  COMMENT '状态: active/expired/revoked/exhausted';

-- 3. 版本功能配置表
CREATE TABLE IF NOT EXISTS tier_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tier VARCHAR(20) NOT NULL COMMENT '版本: basic/pro/test/trial',
    feature_code VARCHAR(50) NOT NULL COMMENT '功能代码',
    feature_name VARCHAR(100) COMMENT '功能名称（展示用）',
    description TEXT COMMENT '功能描述',
    is_active BOOLEAN DEFAULT TRUE COMMENT '是否启用',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_tier_feature (tier, feature_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='版本功能配置表';

-- 4. 升级记录表
CREATE TABLE IF NOT EXISTS upgrade_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    target_key_id BIGINT NOT NULL COMMENT '被升级的主激活码ID',
    upgrade_key_id BIGINT NOT NULL COMMENT '使用的升级码/扩展码ID',
    from_tier VARCHAR(20) NOT NULL COMMENT '原版本',
    to_tier VARCHAR(20) NOT NULL COMMENT '目标版本',
    upgraded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '升级时间',
    operator_type VARCHAR(20) DEFAULT 'user' COMMENT 'user/admin',
    remark TEXT COMMENT '备注',
    INDEX idx_target_key (target_key_id),
    INDEX idx_upgrade_key (upgrade_key_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='激活码升级记录表';

-- 5. 激活码功能权限表（扩展包用）
CREATE TABLE IF NOT EXISTS key_features (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_id BIGINT NOT NULL COMMENT '主激活码ID (verification_keys.id)',
    feature_code VARCHAR(50) NOT NULL COMMENT '功能代码',
    granted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '授予时间',
    expires_at TIMESTAMP NULL COMMENT '独立过期时间（扩展包用）',
    source VARCHAR(20) NOT NULL COMMENT '来源: tier/addon/upgrade',
    source_key_id BIGINT NULL COMMENT '来源激活码ID',
    UNIQUE KEY uk_key_feature (key_id, feature_code),
    INDEX idx_key_id (key_id),
    INDEX idx_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='激活码功能权限表';

-- 6. 预置 tier_config 数据

-- basic 版功能（老 code + 新 code 两套并存）
INSERT INTO tier_config (tier, feature_code, feature_name) VALUES
('basic', 'basic_chat', '基础聊天'),
('basic', 'basic_skills', '基础Skills'),
('basic', 'history_7days', '7天历史记录'),
('basic', 'agent-team', 'Agent Team'),
('basic', 'orchestrator', 'Orchestrator'),
('basic', 'memory-core', 'Memory Core');

-- pro 版功能（包含 basic 全部 + pro 专属）
INSERT INTO tier_config (tier, feature_code, feature_name) VALUES
('pro', 'basic_chat', '基础聊天'),
('pro', 'basic_skills', '基础Skills'),
('pro', 'agent-team', 'Agent Team'),
('pro', 'orchestrator', 'Orchestrator'),
('pro', 'memory-core', 'Memory Core'),
('pro', 'advanced_skills', '高级Skills'),
('pro', 'history_unlimited', '无限历史记录'),
('pro', 'priority_response', '优先响应'),
('pro', 'advanced_model', '高级模型');

-- test 版功能（与 basic 相同）
INSERT INTO tier_config (tier, feature_code, feature_name) VALUES
('test', 'basic_chat', '基础聊天'),
('test', 'basic_skills', '基础Skills'),
('test', 'history_7days', '7天历史记录'),
('test', 'agent-team', 'Agent Team'),
('test', 'orchestrator', 'Orchestrator'),
('test', 'memory-core', 'Memory Core');

-- trial 版功能（与 basic 相同）
INSERT INTO tier_config (tier, feature_code, feature_name) VALUES
('trial', 'basic_chat', '基础聊天'),
('trial', 'basic_skills', '基础Skills'),
('trial', 'history_7days', '7天历史记录'),
('trial', 'agent-team', 'Agent Team'),
('trial', 'orchestrator', 'Orchestrator'),
('trial', 'memory-core', 'Memory Core');
