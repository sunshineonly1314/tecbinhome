#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
检查特定密钥状态
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST

import pymysql

KEY_TO_CHECK = "clawd-1769674484039-b5fdc25b"

conn = pymysql.connect(
    host=SERVER_HOST,
    port=3306,
    user='tecbinai',
    password='hcBsTHy8ktrZEHCL',
    database='tecbinai',
    charset='utf8mb4'
)

cursor = conn.cursor(pymysql.cursors.DictCursor)

# 查询密钥信息
cursor.execute('''
    SELECT id, key_value, status, activated_at, expires_at, 
           use_count, max_use_count, device_limit, revoke_reason,
           created_at, last_verify_at
    FROM verification_key 
    WHERE key_value = %s
''', (KEY_TO_CHECK,))

result = cursor.fetchone()
if result:
    print("=" * 60)
    print("密钥详情")
    print("=" * 60)
    for key, value in result.items():
        print(f"  {key}: {value}")
    
    # 查询绑定设备
    cursor.execute('''
        SELECT device_id, device_name, os_info, first_bind_at, last_active_at, is_active
        FROM key_device 
        WHERE key_id = %s
    ''', (result['id'],))
    
    devices = cursor.fetchall()
    print(f"\n绑定设备 ({len(devices)} 个):")
    for d in devices:
        device_id_short = d["device_id"][:16] + "..." if d["device_id"] else "N/A"
        print(f"  - {d['device_name']} ({device_id_short})")
        print(f"    active={d['is_active']}, last={d['last_active_at']}")
else:
    print("未找到该密钥!")

conn.close()
