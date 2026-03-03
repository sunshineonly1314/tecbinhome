import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 查询可用的测试码
cursor.execute('''
    SELECT key_value, use_count, max_use_count, expires_at
    FROM verification_keys 
    WHERE key_value LIKE 'test-%%'
      AND status = 'active'
      AND use_count < max_use_count
      AND expires_at > NOW()
    ORDER BY use_count ASC
    LIMIT 10
''')

results = cursor.fetchall()
print(f"Found {len(results)} available test keys:")
print("-" * 60)
for row in results:
    print(f"{row[0]}  | used: {row[1]}/{row[2]} | expires: {row[3]}")

cursor.close()
conn.close()
