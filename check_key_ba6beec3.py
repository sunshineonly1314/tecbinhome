#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""检查 clawd-1769674487530-ba6beec3 的设备绑定状态"""
import mysql.connector
from server_config import DB_CONFIG

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

KEY = 'clawd-1769674487530-ba6beec3'

# 查激活码信息
cursor.execute("""
    SELECT id, key_value, status, device_limit, expires_at, activated_at
    FROM verification_keys WHERE key_value = %s
""", (KEY,))
row = cursor.fetchone()
if row:
    print(f"ID: {row[0]}")
    print(f"key_value: {row[1]}")
    print(f"status: {row[2]}")
    print(f"device_limit: {row[3]}")
    print(f"expires_at: {row[4]}")
    print(f"activated_at: {row[5]}")
else:
    print("NOT FOUND")
    exit()

# 查所有设备记录（包括非活跃的）
cursor.execute("""
    SELECT id, device_id, device_name, os_info, app_version, is_active,
           first_bind_at, last_active_at, unbind_at, device_fingerprint
    FROM key_devices WHERE key_id = %s
    ORDER BY is_active DESC, last_active_at DESC
""", (row[0],))

devices = cursor.fetchall()
print(f"\ndevice records: {len(devices)}")
for d in devices:
    print(f"  id={d[0]} | device_id={d[1][:30] if d[1] else 'N/A'}... | name={d[2]} | os={d[3]} | version={d[4]} | active={d[5]} | first={d[6]} | last={d[7]} | unbind={d[8]} | fp={d[9][:20] if d[9] else 'N/A'}...")

cursor.close()
conn.close()
