# -*- coding: utf-8 -*-
"""
诊断Key过期问题和设备绑定情况
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import io
from datetime import datetime, timedelta

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

def main():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor(dictionary=True)
    
    print("=" * 80)
    print("  Key过期问题诊断报告")
    print("  生成时间:", datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
    print("=" * 80)
    
    # 1. 检查今天有验证活动的key
    today = datetime.now().date()
    cursor.execute("""
        SELECT key_value, status, expires_at, last_verify_at, use_count, device_limit
        FROM verification_keys 
        WHERE last_verify_at >= %s
        ORDER BY last_verify_at DESC
        LIMIT 50
    """, (today,))
    today_keys = cursor.fetchall()
    
    print(f"\n[1] 今天有验证活动的Key ({len(today_keys)}个)")
    print("-" * 80)
    for row in today_keys:
        exp = row['expires_at'].strftime("%Y-%m-%d") if row['expires_at'] else "无"
        last = row['last_verify_at'].strftime("%H:%M:%S") if row['last_verify_at'] else "无"
        print(f"  {row['key_value'][:30]:<30} | 状态:{row['status']:<10} | 过期:{exp} | 最后验证:{last}")
    
    # 2. 检查revoked状态的测试码
    cursor.execute("""
        SELECT COUNT(*) as cnt, 
               MIN(created_at) as first_created,
               MAX(created_at) as last_created
        FROM verification_keys 
        WHERE key_value LIKE 'test-%' AND status = 'revoked'
    """)
    revoked_info = cursor.fetchone()
    
    print(f"\n[2] 测试码撤销情况")
    print("-" * 80)
    print(f"  被撤销的测试码数量: {revoked_info['cnt']}")
    print(f"  创建时间范围: {revoked_info['first_created']} ~ {revoked_info['last_created']}")
    
    # 3. 检查设备绑定表
    cursor.execute("""
        SELECT 
            COUNT(*) as total,
            COUNT(DISTINCT key_id) as unique_keys,
            COUNT(DISTINCT device_id) as unique_devices,
            SUM(CASE WHEN is_active = 1 THEN 1 ELSE 0 END) as active_bindings
        FROM key_devices
    """)
    device_stats = cursor.fetchone()
    
    print(f"\n[3] 设备绑定统计")
    print("-" * 80)
    print(f"  总绑定记录: {device_stats['total']}")
    print(f"  绑定的Key数: {device_stats['unique_keys']}")
    print(f"  绑定的设备数: {device_stats['unique_devices']}")
    print(f"  活跃绑定数: {device_stats['active_bindings']}")
    
    # 4. 查看有多设备绑定的key
    cursor.execute("""
        SELECT k.key_value, COUNT(d.id) as device_count, k.device_limit,
               GROUP_CONCAT(d.device_name SEPARATOR ', ') as devices
        FROM verification_keys k
        JOIN key_devices d ON k.id = d.key_id AND d.is_active = 1
        GROUP BY k.id, k.key_value, k.device_limit
        HAVING COUNT(d.id) >= 1
        ORDER BY device_count DESC
        LIMIT 20
    """)
    multi_device_keys = cursor.fetchall()
    
    print(f"\n[4] 多设备绑定的Key (Top 20)")
    print("-" * 80)
    for row in multi_device_keys:
        devices = row['devices'][:50] + "..." if row['devices'] and len(row['devices']) > 50 else row['devices']
        print(f"  {row['key_value'][:30]:<30} | 绑定:{row['device_count']}/{row['device_limit']} | 设备:{devices}")
    
    # 5. 检查设备绑定详情（查看是否有重复设备ID）
    cursor.execute("""
        SELECT device_id, COUNT(*) as cnt, 
               GROUP_CONCAT(DISTINCT key_value SEPARATOR ', ') as keys_used
        FROM key_devices 
        WHERE is_active = 1
        GROUP BY device_id
        HAVING COUNT(*) > 1
        ORDER BY cnt DESC
        LIMIT 10
    """)
    dup_devices = cursor.fetchall()
    
    print(f"\n[5] 使用多个Key的设备 (可能是共享设备)")
    print("-" * 80)
    if dup_devices:
        for row in dup_devices:
            keys = row['keys_used'][:60] + "..." if row['keys_used'] and len(row['keys_used']) > 60 else row['keys_used']
            print(f"  设备ID:{row['device_id'][:20]}... | 使用了{row['cnt']}个Key: {keys}")
    else:
        print("  暂无发现")
    
    # 6. 查看最近的设备绑定活动
    cursor.execute("""
        SELECT d.device_id, d.device_name, d.os_info, d.app_version, 
               d.first_bind_at, d.last_active_at, k.key_value
        FROM key_devices d
        JOIN verification_keys k ON d.key_id = k.id
        WHERE d.is_active = 1
        ORDER BY d.last_active_at DESC
        LIMIT 20
    """)
    recent_devices = cursor.fetchall()
    
    print(f"\n[6] 最近活跃的设备 (Top 20)")
    print("-" * 80)
    for row in recent_devices:
        last = row['last_active_at'].strftime("%m-%d %H:%M") if row['last_active_at'] else "无"
        name = row['device_name'][:15] if row['device_name'] else "未知"
        print(f"  {name:<15} | {row['os_info'][:20] if row['os_info'] else 'N/A':<20} | 最后活跃:{last} | Key:{row['key_value'][:25]}...")
    
    # 7. 检查是否有时间问题
    cursor.execute("SELECT NOW() as db_time")
    db_time = cursor.fetchone()
    print(f"\n[7] 时间检查")
    print("-" * 80)
    print(f"  本地时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}")
    print(f"  数据库时间: {db_time['db_time']}")
    
    cursor.close()
    conn.close()
    
    print("\n" + "=" * 80)
    print("  诊断完成")
    print("=" * 80)

if __name__ == "__main__":
    main()
