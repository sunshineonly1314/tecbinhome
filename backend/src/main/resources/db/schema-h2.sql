-- H2 数据库初始化脚本（测试环境用，需与生产表结构保持一致）

-- 用户表
CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    nickname VARCHAR(64),
    avatar VARCHAR(512) DEFAULT '/images/default-avatar.png',
    email VARCHAR(128),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- 验证秘钥表
CREATE TABLE IF NOT EXISTS verification_keys (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT,
    key_value VARCHAR(128) UNIQUE NOT NULL,
    purchase_order_id VARCHAR(128),
    status VARCHAR(20) DEFAULT 'active',
    expires_at TIMESTAMP,
    activated_at TIMESTAMP,
    use_count INT DEFAULT 0,
    max_use_count INT DEFAULT 2,
    device_limit INT DEFAULT 2,
    last_verify_at TIMESTAMP,
    tier VARCHAR(20) DEFAULT 'basic',
    key_type VARCHAR(20) DEFAULT 'license',
    upgrade_from_tier VARCHAR(20),
    upgrade_to_tier VARCHAR(20),
    parent_key_id BIGINT,
    addon_type VARCHAR(50),
    channel VARCHAR(50),
    revoke_reason VARCHAR(512),
    revoked_at TIMESTAMP,
    device_clean_count INT DEFAULT 0,
    last_device_clean_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 授权码设备绑定表
CREATE TABLE IF NOT EXISTS key_devices (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_id BIGINT NOT NULL,
    key_value VARCHAR(128),
    device_id VARCHAR(128) NOT NULL,
    device_name VARCHAR(128),
    device_fingerprint VARCHAR(256),
    os_info VARCHAR(128),
    app_version VARCHAR(32),
    first_bind_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_active_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN DEFAULT TRUE,
    unbind_at TIMESTAMP,
    session_salt VARCHAR(64),
    previous_salt VARCHAR(64),
    salt_expires_at BIGINT,
    previous_salt_expires_at BIGINT,
    device_reputation INT DEFAULT 100,
    sign_version INT DEFAULT 1
);

-- 技能表
CREATE TABLE IF NOT EXISTS skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    skill_id VARCHAR(32) UNIQUE NOT NULL,
    name VARCHAR(128) NOT NULL,
    name_en VARCHAR(128),
    icon VARCHAR(64) DEFAULT 'default',
    type VARCHAR(32) DEFAULT 'TOOL-KIT',
    difficulty VARCHAR(16) DEFAULT 'MEDIUM',
    rating DECIMAL(2,1) DEFAULT 4.5,
    view_count INT DEFAULT 0,
    summary CLOB,
    description CLOB,
    includes CLOB,
    use_cases CLOB,
    download_url VARCHAR(512),
    tags CLOB,
    gitee_path VARCHAR(256),
    last_commit_sha VARCHAR(64),
    sort_order INT DEFAULT 0,
    enabled TINYINT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    deleted TINYINT DEFAULT 0
);

-- 用户反馈表
CREATE TABLE IF NOT EXISTS feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    content CLOB NOT NULL,
    contact VARCHAR(200),
    page VARCHAR(50),
    ip_address VARCHAR(64),
    user_agent VARCHAR(512),
    status VARCHAR(20) DEFAULT 'pending',
    admin_note CLOB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 同步状态表
CREATE TABLE IF NOT EXISTS sync_state (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sync_type VARCHAR(50) NOT NULL,
    last_version BIGINT DEFAULT 0,
    last_sync_time TIMESTAMP,
    last_sync_count INT DEFAULT 0,
    status VARCHAR(20) DEFAULT 'SUCCESS',
    remark VARCHAR(512),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 系统通知表
CREATE TABLE IF NOT EXISTS system_notifications (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    notification_type VARCHAR(32) NOT NULL,
    title VARCHAR(256) NOT NULL,
    content CLOB,
    priority INT DEFAULT 0,
    display_style VARCHAR(32) DEFAULT 'dialog',
    target_tier VARCHAR(64) DEFAULT 'all',
    target_version_min VARCHAR(32),
    target_version_max VARCHAR(32),
    action_text VARCHAR(64),
    action_url VARCHAR(512),
    action_type VARCHAR(32),
    start_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    end_time TIMESTAMP,
    show_once BOOLEAN DEFAULT FALSE,
    show_interval_hours INT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 通知已读记录表
CREATE TABLE IF NOT EXISTS notification_read_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_value VARCHAR(128) NOT NULL,
    device_id VARCHAR(128) NOT NULL,
    notification_id BIGINT NOT NULL,
    shown_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    action_taken VARCHAR(32)
);

-- 应用版本配置表
CREATE TABLE IF NOT EXISTS app_version_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    platform VARCHAR(32) NOT NULL,
    min_version VARCHAR(32) NOT NULL,
    latest_version VARCHAR(32) NOT NULL,
    download_url VARCHAR(512),
    update_message VARCHAR(512),
    force_update BOOLEAN DEFAULT FALSE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 请求 nonce 记录表（防重放）
CREATE TABLE IF NOT EXISTS request_nonce_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    nonce VARCHAR(64) NOT NULL,
    key_value VARCHAR(128),
    used_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 客户端反馈表
CREATE TABLE IF NOT EXISTS client_feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    client_id VARCHAR(64),
    device_id VARCHAR(128),
    type VARCHAR(32),
    content CLOB,
    contact VARCHAR(200),
    attachments CLOB,
    app_version VARCHAR(32),
    platform VARCHAR(32),
    page VARCHAR(64),
    user_agent VARCHAR(512),
    ip_address VARCHAR(64),
    status VARCHAR(20) DEFAULT 'pending',
    admin_note CLOB,
    client_created_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 技术支持群二维码表
CREATE TABLE IF NOT EXISTS support_qrcode_groups (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    group_type VARCHAR(20) DEFAULT 'official',
    group_name VARCHAR(128),
    qrcode_image BLOB,
    image_mime VARCHAR(32),
    is_enabled BOOLEAN DEFAULT TRUE,
    sort_order INT DEFAULT 0,
    member_count INT DEFAULT 0,
    max_members INT DEFAULT 200,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expired_at TIMESTAMP
);

-- 系统配置表
CREATE TABLE IF NOT EXISTS system_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    config_key VARCHAR(128) UNIQUE NOT NULL,
    config_value CLOB,
    description VARCHAR(256),
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 每日设备活跃统计快照表
CREATE TABLE IF NOT EXISTS daily_device_stats (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    stat_date DATE NOT NULL UNIQUE,
    dau INT NOT NULL DEFAULT 0,
    mau INT NOT NULL DEFAULT 0,
    total_devices INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 日志上报工单表
CREATE TABLE IF NOT EXISTS log_reports (
    id              VARCHAR(64)     NOT NULL PRIMARY KEY,
    ticket_code     VARCHAR(6)      NOT NULL,
    device_id       VARCHAR(128)    NOT NULL,
    description     CLOB            NOT NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'pending',
    reply_content   CLOB            NULL,
    replied_at      TIMESTAMP       NULL,
    context_json    CLOB            NOT NULL,
    log_entries_path VARCHAR(255)   NOT NULL,
    log_entry_count  INT            NOT NULL DEFAULT 0,
    attachments_json CLOB           NULL,
    attachment_count INT            NOT NULL DEFAULT 0,
    submitted_at    TIMESTAMP       NOT NULL,
    created_at      TIMESTAMP       NOT NULL,
    updated_at      TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_ticket_code ON log_reports (ticket_code);
CREATE INDEX IF NOT EXISTS idx_lr_device_id ON log_reports (device_id);
CREATE INDEX IF NOT EXISTS idx_lr_status ON log_reports (status);
CREATE INDEX IF NOT EXISTS idx_lr_created_at ON log_reports (created_at);
CREATE INDEX IF NOT EXISTS idx_lr_device_submitted ON log_reports (device_id, submitted_at);

-- 套餐购买方案表
CREATE TABLE IF NOT EXISTS purchase_plans (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    plan_id VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    badge VARCHAR(64) DEFAULT '',
    price VARCHAR(32) NOT NULL,
    price_note VARCHAR(32) DEFAULT '',
    description VARCHAR(256) DEFAULT '',
    features CLOB,
    purchase_url VARCHAR(512) DEFAULT '',
    highlight TINYINT DEFAULT 0,
    sort_order INT DEFAULT 0,
    is_enabled TINYINT DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 插入测试数据
INSERT INTO users (username, password, nickname, email) VALUES
('admin', '$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iAt6Z5EH', 'Admin', 'admin@tecbinai.com');

INSERT INTO skills (skill_id, name, name_en, icon, type, difficulty, rating, summary, description) VALUES
('SKILL-001', 'AI 智能助手', 'AI Assistant', 'robot', 'AI-AGENT', 'MEDIUM', 4.8, '智能对话助手，支持多轮对话', '# AI 智能助手\n\n这是一个功能强大的 AI 智能助手技能包。'),
('SKILL-002', '代码生成器', 'Code Generator', 'code', 'AI-PROMPT', 'BASIC', 4.5, '自动生成高质量代码', '# 代码生成器\n\n快速生成各种编程语言的代码片段。'),
('SKILL-003', '工作流自动化', 'Workflow Automation', 'workflow', 'WORKFLOW', 'EXPERT', 4.9, '企业级工作流自动化方案', '# 工作流自动化\n\n提供完整的工作流自动化解决方案。');

INSERT INTO sync_state (sync_type, last_version, status, remark) VALUES
('skills_proxy', 0, 'SUCCESS', '初始化');

INSERT INTO system_config (config_key, config_value, description) VALUES
('purchase_xianyu_url', '', '闲鱼购买链接');
