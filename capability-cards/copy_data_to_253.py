# -*- coding: utf-8 -*-
"""将 117 上的 capability_cards 数据复制到 253"""
import sys
import os
import pymysql

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

# 从 117 读取
conn117 = pymysql.connect(**DB_CONFIG)
cur117 = conn117.cursor()
cur117.execute('SELECT cards_json, cards_count, published_at, source_stats FROM capability_cards ORDER BY id DESC LIMIT 1')
row = cur117.fetchone()
conn117.close()

if not row:
    print('No data in 117')
    exit(1)

print(f'Read from 117: cards_count={row[1]}, published_at={row[2]}, json_len={len(row[0])}')

# 写入 253
conn253 = pymysql.connect(
    host='106.15.198.253', port=3310,
    user='root', password='sunbingood@123',
    database='tecbinai', charset='utf8mb4'
)
cur253 = conn253.cursor()
cur253.execute(
    'INSERT INTO capability_cards (cards_json, cards_count, published_at, source_stats) VALUES (%s, %s, %s, %s)',
    (row[0], row[1], row[2], row[3])
)
conn253.commit()
cur253.execute('SELECT COUNT(*) FROM capability_cards')
print(f'Rows in 253: {cur253.fetchone()[0]}')
conn253.close()
print('Data copied to 253 OK!')
