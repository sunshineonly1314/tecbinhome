# -*- coding: utf-8 -*-
import mysql.connector
import sys
from server_config import DB_CONFIG

# 数据库连接配置（基于统一配置，添加额外参数）
config = dict(DB_CONFIG)
config['connect_timeout'] = 60
config['autocommit'] = True

# SQL语句
sql_statements = [
    "CREATE DATABASE IF NOT EXISTS tecbinai DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci",
    "USE tecbinai",
    
    # 删除已存在的表（按依赖顺序）
    "DROP TABLE IF EXISTS feedback",
    "DROP TABLE IF EXISTS verification_keys",
    "DROP TABLE IF EXISTS skills",
    "DROP TABLE IF EXISTS users",
    
    # 创建用户表
    """CREATE TABLE users (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表'""",
    
    # 创建验证秘钥表
    """CREATE TABLE verification_keys (
        id BIGINT PRIMARY KEY AUTO_INCREMENT,
        user_id BIGINT NOT NULL COMMENT '用户 ID',
        key_value VARCHAR(128) UNIQUE NOT NULL COMMENT '秘钥值',
        purchase_order_id VARCHAR(128) COMMENT '闲鱼订单号',
        status ENUM('active', 'expired', 'revoked') DEFAULT 'active' COMMENT '状态',
        expires_at TIMESTAMP NULL COMMENT '过期时间',
        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
        INDEX idx_user_id (user_id),
        INDEX idx_key_value (key_value),
        INDEX idx_status (status),
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='验证秘钥表'""",
    
    # 创建技能表
    """CREATE TABLE skills (
        id BIGINT PRIMARY KEY AUTO_INCREMENT,
        skill_id VARCHAR(32) UNIQUE NOT NULL COMMENT '技能唯一标识',
        name VARCHAR(128) NOT NULL COMMENT '技能名称（中文）',
        name_en VARCHAR(128) COMMENT '技能名称（英文）',
        icon VARCHAR(64) DEFAULT 'default' COMMENT '图标名称',
        type VARCHAR(32) DEFAULT 'TOOL-KIT' COMMENT '类型',
        difficulty VARCHAR(16) DEFAULT 'MEDIUM' COMMENT '难度',
        rating DECIMAL(2,1) DEFAULT 4.5 COMMENT '评分',
        view_count INT DEFAULT 0 COMMENT '查看次数',
        summary TEXT COMMENT '简短描述',
        description LONGTEXT COMMENT '详细描述',
        includes JSON COMMENT '包含内容',
        use_cases JSON COMMENT '适用场景',
        download_url VARCHAR(512) COMMENT '下载链接',
        tags JSON COMMENT '搜索标签',
        gitee_path VARCHAR(256) COMMENT 'Gitee 仓库路径',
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='技能表'""",
    
    # 创建反馈表
    """CREATE TABLE feedback (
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
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户反馈表'""",
    
    # 插入测试数据 - 技能
    """INSERT INTO skills (skill_id, name, name_en, icon, type, difficulty, rating, summary, description, enabled) VALUES
    ('SKILL-001', 'AI 智能助手', 'AI Assistant', 'robot', 'AI-AGENT', 'MEDIUM', 4.8, '智能对话助手，支持多轮对话', '# AI 智能助手\\n\\n这是一个功能强大的 AI 智能助手技能包。', 1),
    ('SKILL-002', '代码生成器', 'Code Generator', 'code', 'AI-PROMPT', 'BASIC', 4.5, '自动生成高质量代码', '# 代码生成器\\n\\n快速生成各种编程语言的代码片段。', 1),
    ('SKILL-003', '工作流自动化', 'Workflow Automation', 'workflow', 'WORKFLOW', 'EXPERT', 4.9, '企业级工作流自动化方案', '# 工作流自动化\\n\\n提供完整的工作流自动化解决方案。', 1)"""
]

def main():
    import io
    sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')
    
    print("Connecting to cloud MySQL...")
    try:
        conn = mysql.connector.connect(**config)
        cursor = conn.cursor()
        print("Connected!")
        
        for i, sql in enumerate(sql_statements):
            try:
                print(f"Executing SQL {i+1}/{len(sql_statements)}...")
                cursor.execute(sql)
                print(f"  OK")
            except mysql.connector.Error as e:
                print(f"  Error: {e}")
        
        cursor.close()
        conn.close()
        print("\nDatabase initialization completed!")
        
    except mysql.connector.Error as e:
        print(f"Connection failed: {e}")
        sys.exit(1)

if __name__ == "__main__":
    main()
