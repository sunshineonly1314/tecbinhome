"""生成管理员专用授权码"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import secrets
import time
from datetime import datetime, timedelta

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 生成 clawd 格式授权码
timestamp = int(time.time() * 1000)
random_part = secrets.token_hex(4)
key_value = f"clawd-{timestamp}-{random_part}"

# 最高等级配置
expires_at = datetime.now() + timedelta(days=365 * 10)  # 10年有效期
max_use_count = 99999  # 几乎无限次
device_limit = 10  # 10台设备
tier = "pro"  # 最高等级
remark = "admin"  # 备注

cursor.execute('''
    INSERT INTO verification_keys 
    (key_value, status, expires_at, use_count, max_use_count, device_limit, tier, remark, created_at) 
    VALUES (%s, 'active', %s, 0, %s, %s, %s, %s, NOW())
''', (key_value, expires_at, max_use_count, device_limit, tier, remark))

conn.commit()

print("=" * 50)
print("  Admin Key Created!")
print("=" * 50)
print(f"\nKey: {key_value}")
print(f"Status: active")
print(f"Tier: {tier} (highest)")
print(f"Expires: {expires_at.strftime('%Y-%m-%d')} (10 years)")
print(f"Max Use: {max_use_count}")
print(f"Device Limit: {device_limit}")
print(f"Remark: {remark}")
print("\n" + "=" * 50)

cursor.close()
conn.close()
