import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 禁用秘钥
key_id = 2165
cursor.execute("UPDATE verification_keys SET status = 'revoked' WHERE id = %s", (key_id,))
conn.commit()

print(f'已禁用秘钥 ID: {key_id}')
print(f'影响行数: {cursor.rowcount}')

# 验证
cursor.execute("SELECT key_value, status FROM verification_keys WHERE id = %s", (key_id,))
row = cursor.fetchone()
print(f'秘钥: {row[0]}')
print(f'新状态: {row[1]}')

cursor.close()
conn.close()
