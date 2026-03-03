# -*- coding: utf-8 -*-
"""清理 253 上的小数据集，保留从 117 同步的 1989 条完整数据"""
import pymysql

conn = pymysql.connect(
    host='106.15.198.253', port=3310,
    user='root', password='sunbingood@123',
    database='tecbinai', charset='utf8mb4'
)
cur = conn.cursor()

# 查看所有行
cur.execute('SELECT id, cards_count, published_at FROM capability_cards ORDER BY id')
for row in cur.fetchall():
    print(f'id={row[0]}, cards_count={row[1]}, published_at={row[2]}')

# 删除 cards_count < 1000 的行（347 条那批是不完整的）
cur.execute('DELETE FROM capability_cards WHERE cards_count < 1000')
conn.commit()

print(f'\nAfter cleanup:')
cur.execute('SELECT id, cards_count, published_at FROM capability_cards ORDER BY id')
for row in cur.fetchall():
    print(f'id={row[0]}, cards_count={row[1]}, published_at={row[2]}')

conn.close()
print('Fix done!')
