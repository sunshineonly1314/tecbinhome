import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 查找测试设备绑定
print("=== 检查测试设备绑定 ===")
cursor.execute("""
    SELECT key_id, key_value, device_id, device_name, is_active 
    FROM key_devices 
    WHERE device_id LIKE 'test-%' 
       OR device_id LIKE 'verify-%' 
       OR device_id LIKE 'api-test-%'
       OR device_name IN ('Test Device', 'Verify Test', 'API Test')
""")
test_bindings = cursor.fetchall()
print(f"找到 {len(test_bindings)} 条测试设备绑定记录")
for b in test_bindings:
    print(f"  key_id={b[0]}, key={b[1]}, device={b[2]}, name={b[3]}, active={b[4]}")

# 查找受影响的密钥
if test_bindings:
    affected_keys = set(b[0] for b in test_bindings)
    print(f"\n受影响的密钥数: {len(affected_keys)}")
    
    # 显示这些密钥的详细信息
    for key_id in affected_keys:
        cursor.execute("""
            SELECT key_value, status, use_count, device_limit,
                   (SELECT COUNT(1) FROM key_devices WHERE key_id = v.id) as bound_devices
            FROM verification_keys v WHERE id = %s
        """, (key_id,))
        info = cursor.fetchone()
        if info:
            print(f"  {info[0]}: status={info[1]}, use_count={info[2]}, device_limit={info[3]}, bound_devices={info[4]}")

cursor.close()
conn.close()
