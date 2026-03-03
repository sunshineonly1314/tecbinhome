import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
from datetime import datetime

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor(dictionary=True)

# 检查key状态
cursor.execute('''
    SELECT key_value, status, expires_at, use_count, max_use_count,
           NOW() as db_now,
           expires_at < NOW() as is_expired_in_db
    FROM verification_keys 
    WHERE key_value = 'test-exp5m-j5uy'
''')

result = cursor.fetchone()
print('=== Database Check ===')
for k, v in result.items():
    print(f'{k}: {v}')

print()
print(f'Local time: {datetime.now()}')

cursor.close()
conn.close()
