# -*- coding: utf-8 -*-
"""生成 10 个 clawd 正式授权激活码，有效期 1 年，支持 2 台设备，备注：个人使用"""

import mysql.connector
import secrets
import string
import time
import sys
import io
from datetime import datetime, timedelta
from server_config import DB_CONFIG

if sys.platform == 'win32':
    sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

def main():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor()

    count = 10
    valid_days = 365
    device_limit = 2
    remark = '个人使用'
    # expires_at 设置为 NULL，等待首次激活时自动设置（从首次使用日开始计算）

    generated_keys = []
    timestamp = int(time.time() * 1000)

    for i in range(count):
        random_part = ''.join(secrets.choice(string.ascii_lowercase + string.digits) for _ in range(8))
        key = f'clawd-{timestamp + i}-{random_part}'
        generated_keys.append(key)
        cursor.execute('''
            INSERT INTO verification_keys
            (key_value, status, expires_at, use_count, max_use_count, device_limit, remark, created_at)
            VALUES (%s, 'active', NULL, 0, 9999, %s, %s, NOW())
        ''', (key, device_limit, remark))

    conn.commit()

    print(f"成功生成 {count} 个 clawd 正式授权激活码")
    print(f"有效期: {valid_days} 天（从首次激活开始计算）")
    print(f"设备限制: {device_limit} 台")
    print(f"备注: {remark}")
    print()
    print("=" * 60)
    print("  激活码列表:")
    print("=" * 60)
    for idx, key in enumerate(generated_keys, 1):
        print(f"  {idx:2d}. {key}")
    print("=" * 60)

    cursor.close()
    conn.close()

if __name__ == '__main__':
    main()
