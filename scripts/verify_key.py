import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()
cursor.execute("SELECT key_value, status, expires_at, use_count, max_use_count FROM verification_keys WHERE key_value LIKE 'clawd-1770305185972%'")
row = cursor.fetchone()
if row:
    print(f'Key: {row[0]}')
    print(f'Status: {row[1]}')
    print(f'Expires: {row[2]}')
    print(f'Used/Max: {row[3]}/{row[4]}')
    print('Verified OK!')
else:
    print('Not found!')
cursor.close()
conn.close()
