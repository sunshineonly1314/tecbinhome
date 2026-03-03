import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 查找尾号为 f9b3 的秘钥
cursor.execute("SELECT id, key_value, status, use_count, max_use_count, expires_at, activated_at FROM verification_keys WHERE key_value LIKE '%f9b3'")

results = cursor.fetchall()
for row in results:
    print('ID:', row[0])
    print('Key:', row[1])
    print('Status:', row[2])
    print('Use count:', row[3], '/', row[4])
    print('Expires:', row[5])
    print('Activated:', row[6])
    print('---')

if not results:
    print('未找到尾号为 f9b3 的秘钥')

cursor.close()
conn.close()
