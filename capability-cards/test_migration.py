# -*- coding: utf-8 -*-
"""DB 迁移测试：创建 capability_cards 表"""
import sys
import os
import pymysql

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

conn = pymysql.connect(**DB_CONFIG)
cur = conn.cursor()

cur.execute("""
CREATE TABLE IF NOT EXISTS capability_cards (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    cards_json MEDIUMTEXT NOT NULL COMMENT '完整 capability-cards.json',
    cards_count INT DEFAULT 0 COMMENT '卡片数量',
    published_at DATETIME NOT NULL COMMENT '生成时间',
    source_stats VARCHAR(500) COMMENT '数据源统计',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模型能力卡片'
""")
conn.commit()

cur.execute('DESCRIBE capability_cards')
for row in cur.fetchall():
    print(row)

cur.execute('SELECT COUNT(*) FROM capability_cards')
print(f'Existing rows: {cur.fetchone()[0]}')

conn.close()
print('DB migration OK!')
