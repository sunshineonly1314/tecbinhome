-- Tecbinai 数据库初始化脚本
-- 创建数据库
CREATE DATABASE IF NOT EXISTS tecbinai DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE tecbinai;

-- 用户表
DROP TABLE IF EXISTS verification_keys;
DROP TABLE IF EXISTS users;

CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(64) UNIQUE NOT NULL COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码（BCrypt加密）',
    nickname VARCHAR(64) COMMENT '昵称',
    avatar VARCHAR(512) DEFAULT '/images/default-avatar.png' COMMENT '头像 URL',
    email VARCHAR(128) COMMENT '邮箱',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标记',
    INDEX idx_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- 验证秘钥表
CREATE TABLE verification_keys (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL COMMENT '用户 ID',
    key_value VARCHAR(128) UNIQUE NOT NULL COMMENT '秘钥值',
    purchase_order_id VARCHAR(128) COMMENT '闲鱼订单号',
    status ENUM('active', 'expired', 'revoked') DEFAULT 'active' COMMENT '状态',
    expires_at TIMESTAMP COMMENT '过期时间',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id (user_id),
    INDEX idx_key_value (key_value),
    INDEX idx_status (status),
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='验证秘钥表';

-- 技能表
DROP TABLE IF EXISTS skills;

CREATE TABLE skills (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    skill_id VARCHAR(32) UNIQUE NOT NULL COMMENT '技能唯一标识，如 SKILL-001',
    name VARCHAR(128) NOT NULL COMMENT '技能名称（中文）',
    name_en VARCHAR(128) COMMENT '技能名称（英文）',
    icon VARCHAR(64) DEFAULT 'default' COMMENT '图标名称',
    type VARCHAR(32) DEFAULT 'TOOL-KIT' COMMENT '类型：AI-PROMPT, AI-AGENT, TOOL-KIT, WORKFLOW, ENTERPRISE',
    difficulty VARCHAR(16) DEFAULT 'MEDIUM' COMMENT '难度：BASIC, MEDIUM, EXPERT',
    rating DECIMAL(2,1) DEFAULT 4.5 COMMENT '评分（1-5）',
    view_count INT DEFAULT 0 COMMENT '查看次数',
    summary TEXT COMMENT '简短描述',
    description LONGTEXT COMMENT '详细描述（Markdown）',
    includes JSON COMMENT '包含内容（JSON 数组）',
    use_cases JSON COMMENT '适用场景（JSON 数组）',
    download_url VARCHAR(512) COMMENT '下载链接',
    tags JSON COMMENT '搜索标签（JSON 数组）',
    gitee_path VARCHAR(256) COMMENT 'Gitee 仓库中的路径',
    last_commit_sha VARCHAR(64) COMMENT 'Gitee 最后提交 SHA',
    sort_order INT DEFAULT 0 COMMENT '排序权重',
    enabled TINYINT DEFAULT 1 COMMENT '是否启用',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '逻辑删除标记',
    INDEX idx_skill_id (skill_id),
    INDEX idx_type (type),
    INDEX idx_difficulty (difficulty),
    INDEX idx_enabled (enabled),
    INDEX idx_sort_order (sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='技能表';

-- 用户反馈表
DROP TABLE IF EXISTS feedback;

CREATE TABLE feedback (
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
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户反馈表';

-- ============================================
-- 注意：测试用户请通过注册接口创建
-- 或使用以下 Java 代码生成 BCrypt 密码：
-- 
-- import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
-- BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
-- String hash = encoder.encode("123456");
-- System.out.println(hash);
-- 
-- 然后手动插入：
-- INSERT INTO users (username, password, nickname) VALUES ('admin', '上面生成的hash', 'Admin');
-- ============================================
