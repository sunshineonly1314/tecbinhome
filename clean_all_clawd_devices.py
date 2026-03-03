#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
批量清除所有 clawd 开头正式激活码的设备绑定
- 将 key_devices 表中 is_active 设为 false
- unbind_at 设为 null（运营重置，不触发 24 小时冷却期）
- 保留所有时间信息（expires_at, activated_at, first_bind_at, last_active_at 等）
"""
import mysql.connector
from server_config import DB_CONFIG

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 1. 先统计有多少 clawd 开头的激活码有活跃设备绑定
cursor.execute("""
    SELECT COUNT(DISTINCT vk.id), COUNT(kd.id)
    FROM verification_keys vk
    JOIN key_devices kd ON kd.key_id = vk.id
    WHERE vk.key_value LIKE 'clawd-%'
      AND kd.is_active = 1
""")
key_count, device_count = cursor.fetchone()
print(f"clawd 开头的激活码中，有 {key_count} 个激活码共绑定了 {device_count} 个活跃设备")

if device_count == 0:
    print("\n没有需要清理的设备绑定。")
    cursor.close()
    conn.close()
    exit()

# 2. 列出涉及的激活码及其设备数
cursor.execute("""
    SELECT vk.key_value, vk.status, vk.expires_at, COUNT(kd.id) as device_count
    FROM verification_keys vk
    JOIN key_devices kd ON kd.key_id = vk.id
    WHERE vk.key_value LIKE 'clawd-%'
      AND kd.is_active = 1
    GROUP BY vk.id, vk.key_value, vk.status, vk.expires_at
    ORDER BY vk.key_value
""")
rows = cursor.fetchall()
print(f"\n涉及的激活码列表（共 {len(rows)} 个）:")
print("-" * 80)
for r in rows:
    print(f"  {r[0]} | status={r[1]} | expires={r[2]} | 活跃设备数={r[3]}")
print("-" * 80)

# 3. 执行批量清理：将所有活跃设备标记为解绑，unbind_at 设为 null（不触发冷却期）
cursor.execute("""
    UPDATE key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    SET kd.is_active = 0,
        kd.unbind_at = NULL
    WHERE vk.key_value LIKE 'clawd-%'
      AND kd.is_active = 1
""")
affected = cursor.rowcount
conn.commit()
print(f"\n已清理 {affected} 条设备绑定记录（is_active → false, unbind_at → null）")

# 4. 验证清理结果
cursor.execute("""
    SELECT COUNT(*) FROM key_devices kd
    JOIN verification_keys vk ON kd.key_id = vk.id
    WHERE vk.key_value LIKE 'clawd-%'
      AND kd.is_active = 1
""")
remaining = cursor.fetchone()[0]
print(f"剩余活跃设备绑定数: {remaining}")

if remaining == 0:
    print("\n清理完毕！所有 clawd 激活码的设备绑定已全部清除。")
    print("注意：激活码的有效期、激活时间等信息均已保留。")
else:
    print(f"\n警告：仍有 {remaining} 条活跃绑定未清除！")

cursor.close()
conn.close()
