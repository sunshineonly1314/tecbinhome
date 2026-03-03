# -*- coding: utf-8 -*-
"""验证 DB 中的 capability_cards 数据"""
import sys
import os
import json
import pymysql

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

conn = pymysql.connect(**DB_CONFIG)
cur = conn.cursor()

cur.execute('SELECT id, cards_count, published_at, source_stats, LENGTH(cards_json) as json_len FROM capability_cards ORDER BY id DESC LIMIT 3')
for row in cur.fetchall():
    print(f'id={row[0]}, cards_count={row[1]}, published_at={row[2]}, json_len={row[4]}, stats={row[3]}')

# 检查 JSON 结构
cur.execute('SELECT cards_json FROM capability_cards ORDER BY id DESC LIMIT 1')
data = json.loads(cur.fetchone()[0])
print(f'\nJSON structure: version={data["version"]}, publishedAt={data["publishedAt"]}, cards_count={len(data["cards"])}, signature={"(empty)" if not data["signature"] else data["signature"][:30]+"..."}')

# 展示前3张卡片
print('\nSample cards:')
for card in data['cards'][:3]:
    print(f'  {card["provider"]}:{card["modelId"]} - {card["displayName"]} - strength={card.get("strengthTier")} caps={dict(card["capabilities"])}')

# 展示手动卡片
print('\nManual cards in DB:')
for card in data['cards']:
    if card.get('region') == 'domestic':
        print(f'  {card["provider"]}:{card["modelId"]} - {card["displayName"]} - strength={card.get("strengthTier")}')

conn.close()
print('\nVerification OK!')
