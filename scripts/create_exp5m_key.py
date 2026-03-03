import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import secrets
import string
from datetime import datetime, timedelta

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 生成一个5分钟后过期的测试码
expires_at = datetime.now() + timedelta(minutes=5)
random_part = ''.join(secrets.choice(string.ascii_lowercase + string.digits) for _ in range(4))
key = f"test-exp5m-{random_part}"

cursor.execute('''
    INSERT INTO verification_keys 
    (user_id, key_value, status, expires_at, use_count, max_use_count, created_at) 
    VALUES (NULL, %s, 'active', %s, 0, 9999, NOW())
''', (key, expires_at))

conn.commit()

print(f'=== 5分钟过期测试Key ===')
print(f'Key: {key}')
print(f'创建时间: {datetime.now().strftime("%Y-%m-%d %H:%M:%S")}')
print(f'过期时间: {expires_at.strftime("%Y-%m-%d %H:%M:%S")}')

cursor.close()
conn.close()
