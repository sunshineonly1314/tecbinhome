"""生成正式授权码 - 临时脚本"""
import mysql.connector
import secrets
import time
from datetime import datetime, timedelta
from server_config import DB_CONFIG

# 备注：自用
remark = "自用"

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 生成 clawd 格式授权码
timestamp = int(time.time() * 1000)
random_part = secrets.token_hex(4)
key_value = f"clawd-{timestamp}-{random_part}"

# 正式码配置
expires_at = datetime.now() + timedelta(days=365)  # 1年有效期
max_use_count = 9999
device_limit = 1  # 单设备模式
tier = "basic"

cursor.execute('''
    INSERT INTO verification_keys
    (key_value, purchase_order_id, status, expires_at, use_count, max_use_count, device_limit, tier, created_at)
    VALUES (%s, %s, 'active', %s, 0, %s, %s, %s, NOW())
''', (key_value, remark, expires_at, max_use_count, device_limit, tier))

conn.commit()

print("=" * 50)
print("  Clawd Key Created!")
print("=" * 50)
print(f"\nKey: {key_value}")
print(f"Remark: {remark}")
print(f"Status: active")
print(f"Tier: {tier}")
print(f"Expires: {expires_at.strftime('%Y-%m-%d')} (1 year)")
print(f"Max Use: {max_use_count}")
print(f"Device Limit: {device_limit}")
print("\n" + "=" * 50)

cursor.close()
conn.close()
