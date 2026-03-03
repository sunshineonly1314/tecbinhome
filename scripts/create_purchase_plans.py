"""
创建 purchase_plans 表并插入初始数据
在 253 上海服务器 MySQL 直接执行
"""
import pymysql

DB_253 = {
    'host': '106.15.198.253',
    'port': 3310,
    'user': 'root',
    'password': 'sunbingood@123',
    'database': 'tecbinai',
    'charset': 'utf8mb4',
}

CREATE_TABLE_SQL = """
CREATE TABLE IF NOT EXISTS purchase_plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    plan_id VARCHAR(32) NOT NULL UNIQUE COMMENT '方案标识（basic / professional / oneOnOne）',
    name VARCHAR(64) NOT NULL COMMENT '方案名称',
    badge VARCHAR(64) DEFAULT '' COMMENT '角标文字（如 推荐、热销），空则不展示',
    price VARCHAR(32) NOT NULL COMMENT '价格（含符号，如 ¥29）',
    price_note VARCHAR(32) DEFAULT '' COMMENT '价格备注（如 /月）',
    description VARCHAR(256) DEFAULT '' COMMENT '一句话描述',
    features TEXT COMMENT '特性列表 JSON 数组',
    purchase_url VARCHAR(512) DEFAULT '' COMMENT '购买链接（闲鱼）',
    highlight TINYINT DEFAULT 0 COMMENT '是否高亮推荐（1=是）',
    sort_order INT DEFAULT 0 COMMENT '展示排序（升序）',
    is_enabled TINYINT DEFAULT 1 COMMENT '是否启用',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='套餐购买方案';
"""

INSERT_DATA_SQL = """
INSERT INTO purchase_plans (plan_id, name, badge, price, price_note, description, features, purchase_url, highlight, sort_order) VALUES
('basic', '基础版', '', '¥29', '/月', '轻松入门，满足日常需求',
 '["基础 AI 对话", "常用技能包", "社区支持"]',
 '', 0, 1),
('professional', '专业版', '推荐', '¥69', '/月', '全面提效，专业开发者首选',
 '["全部 AI 对话模型", "所有技能包", "优先技术支持", "高级自定义配置"]',
 '', 1, 2),
('oneOnOne', '1v1版', '尊享', '¥199', '/次', '一对一专属服务，问题即时解决',
 '["专属一对一服务", "远程协助", "定制化解决方案", "即时响应"]',
 '', 0, 3)
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    badge = VALUES(badge),
    price = VALUES(price),
    price_note = VALUES(price_note),
    description = VALUES(description),
    features = VALUES(features),
    highlight = VALUES(highlight),
    sort_order = VALUES(sort_order);
"""

# 同时在 system_config 插入 fallback URL
INSERT_FALLBACK_SQL = """
INSERT INTO system_config (config_key, config_value, description)
VALUES ('purchase_plans_fallback_url', 'https://m.tb.cn/h.7Jaij2B?tk=FT4gU7cFsKQ', '套餐购买方案兜底链接')
ON DUPLICATE KEY UPDATE config_value = VALUES(config_value);
"""


def main():
    conn = pymysql.connect(**DB_253)
    try:
        with conn.cursor() as cursor:
            print("1. 创建 purchase_plans 表...")
            cursor.execute(CREATE_TABLE_SQL)
            print("   OK - 表创建成功")

            print("2. 插入初始数据...")
            cursor.execute(INSERT_DATA_SQL)
            print(f"   OK - 插入/更新 {cursor.rowcount} 条方案")

            print("3. 插入 fallback URL 到 system_config...")
            cursor.execute(INSERT_FALLBACK_SQL)
            print(f"   OK - fallback URL 配置完成")

            conn.commit()

            # 验证
            cursor.execute("SELECT plan_id, name, price, highlight FROM purchase_plans ORDER BY sort_order")
            rows = cursor.fetchall()
            print("\n当前方案列表:")
            for row in rows:
                highlight = " *" if row[3] else ""
                print(f"   {row[0]:15s} | {row[1]:6s} | {row[2]:6s}{highlight}")

        print("\n全部完成!")
    finally:
        conn.close()


if __name__ == '__main__':
    main()
