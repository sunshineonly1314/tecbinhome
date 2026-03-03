import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 查看 d6fb 秘钥绑定的设备
cursor.execute("""
    SELECT kd.device_id, kd.device_name, kd.is_active, kd.first_bind_at, kd.last_active_at
    FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = 'clawd-1769674485700-a389d6fb'
""")

print('Devices bound to d6fb key:')
devices = cursor.fetchall()
for d in devices:
    print(f'  - {d[0][:20]}... | {d[1]} | active={d[2]} | first={d[3]}')

# 删除测试设备（device_id 包含 test）
cursor.execute("""
    DELETE kd FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = 'clawd-1769674485700-a389d6fb'
    AND kd.device_id LIKE '%test%'
""")
conn.commit()
print(f'\nDeleted {cursor.rowcount} test devices')

# 再次查看
cursor.execute("""
    SELECT kd.device_id, kd.device_name, kd.is_active
    FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = 'clawd-1769674485700-a389d6fb'
""")
print('\nRemaining devices:')
for d in cursor.fetchall():
    print(f'  - {d[0][:20]}... | {d[1]} | active={d[2]}')

cursor.close()
conn.close()
