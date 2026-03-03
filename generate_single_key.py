#!/usr/bin/env python3
"""生成单个正式激活码"""

import uuid
import time
import pymysql
from datetime import datetime, timedelta
from server_config import DB_CONFIG

def generate_key_value():
    """生成卡密值: clawd-{timestamp}-{uuid8}"""
    uid = uuid.uuid4().hex[:8]
    timestamp = int(time.time() * 1000)
    return f"clawd-{timestamp}-{uid}"

# 生成1个激活码，有效期365天（从首次激活开始计算）
key_value = generate_key_value()
# expires_at 设置为 NULL，等待首次激活时自动设置
created_at = datetime.now()

print("=" * 60)
print("生成正式激活码")
print("=" * 60)

# 连接数据库
conn = pymysql.connect(**DB_CONFIG)
cursor = conn.cursor()

try:
    # 插入数据库
    sql = """
    INSERT INTO verification_keys
    (user_id, key_value, purchase_order_id, status, expires_at, created_at)
    VALUES (%s, %s, %s, %s, %s, %s)
    """

    cursor.execute(sql, (None, key_value, None, 'active', None, created_at))
    conn.commit()

    print(f"\n[OK] 激活码已生成并写入数据库")
    print(f"\n激活码: {key_value}")
    print(f"有效期: 365天（从首次激活开始计算）")
    print(f"状态: active")
    print("\n" + "=" * 60)

except Exception as e:
    print(f"错误: {e}")
    conn.rollback()
finally:
    cursor.close()
    conn.close()
