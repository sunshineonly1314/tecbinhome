#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
清除密钥 clawd-1769674486305-7bb6419f 的设备绑定记录
用户要换操作系统，需要删除旧设备记录以便重新绑定
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

KEY_VALUE = 'clawd-1769674486305-7bb6419f'

# 1. 查看当前绑定的设备
print("=" * 60)
print(f"密钥: {KEY_VALUE}")
print("=" * 60)

cursor.execute("""
    SELECT kd.id, kd.device_id, kd.device_name, kd.os_info, kd.is_active,
           kd.first_bind_at, kd.last_active_at
    FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = %s
""", (KEY_VALUE,))

devices = cursor.fetchall()
print(f"\n当前绑定设备数: {len(devices)}")
for d in devices:
    print(f"  ID={d[0]} | device={d[1]} | name={d[2]} | os={d[3]} | active={d[4]} | first={d[5]} | last={d[6]}")

if not devices:
    print("\n没有找到设备记录，无需清除。")
    cursor.close()
    conn.close()
    exit()

# 2. 删除所有设备记录（硬删除，避免冷却期限制）
cursor.execute("""
    DELETE kd FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = %s
""", (KEY_VALUE,))
conn.commit()
print(f"\n已删除 {cursor.rowcount} 条设备记录")

# 3. 确认清除完毕
cursor.execute("""
    SELECT COUNT(*) FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value = %s
""", (KEY_VALUE,))
remaining = cursor.fetchone()[0]
print(f"剩余设备记录: {remaining}")
print("\n清除完毕，用户可以在新系统上重新绑定设备。")

cursor.close()
conn.close()
