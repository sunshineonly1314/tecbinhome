"""查询已绑定设备的key"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor(dictionary=True)

# 查询已绑定设备的key
cursor.execute('''
    SELECT v.id, v.key_value, v.status, v.expires_at,
           d.device_id, d.device_name
    FROM verification_keys v
    INNER JOIN key_devices d ON v.id = d.key_id AND d.is_active = 1
    WHERE v.status = 'active'
      AND (v.expires_at IS NULL OR v.expires_at > NOW())
    ORDER BY d.last_active_at DESC
    LIMIT 10
''')

results = cursor.fetchall()
print("=== 已绑定设备的Key ===\n")
for r in results:
    print(f"Key: {r['key_value']}")
    print(f"  Status: {r['status']}")
    print(f"  Expires: {r['expires_at']}")
    print(f"  Device ID: {r['device_id']}")
    print(f"  Device Name: {r['device_name'] or 'N/A'}")
    print()

cursor.close()
conn.close()
