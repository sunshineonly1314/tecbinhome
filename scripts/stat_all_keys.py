# -*- coding: utf-8 -*-
"""
统计所有验证码使用情况（测试码 + 正式码）
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import io
from datetime import datetime

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')

def main():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor(dictionary=True)
    
    print("=" * 80)
    print("  Tecbinai 验证码统计报告")
    print("  生成时间:", datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
    print("=" * 80)
    
    # 1. 总体统计
    cursor.execute("""
        SELECT 
            COUNT(*) as total,
            SUM(CASE WHEN key_value LIKE 'test-%' THEN 1 ELSE 0 END) as test_cnt,
            SUM(CASE WHEN key_value LIKE 'clawd-%' THEN 1 ELSE 0 END) as clawd_cnt,
            SUM(CASE WHEN key_value NOT LIKE 'test-%' AND key_value NOT LIKE 'clawd-%' THEN 1 ELSE 0 END) as other_cnt
        FROM verification_keys
    """)
    totals = cursor.fetchone()
    
    print(f"\n[1] 验证码总数")
    print("-" * 60)
    print(f"  总计:          {totals['total']}")
    print(f"  测试码(test-): {totals['test_cnt']}")
    print(f"  正式码(clawd-): {totals['clawd_cnt']}")
    print(f"  其他格式:       {totals['other_cnt']}")
    
    # 2. 测试码详细统计
    cursor.execute("""
        SELECT 
            COUNT(*) as total,
            SUM(CASE WHEN status = 'active' THEN 1 ELSE 0 END) as active,
            SUM(CASE WHEN status = 'expired' THEN 1 ELSE 0 END) as expired,
            SUM(CASE WHEN status = 'exhausted' THEN 1 ELSE 0 END) as exhausted,
            SUM(use_count) as total_uses,
            SUM(CASE WHEN use_count = 0 THEN 1 ELSE 0 END) as never_used,
            SUM(CASE WHEN use_count > 0 THEN 1 ELSE 0 END) as used,
            SUM(CASE WHEN expires_at < NOW() THEN 1 ELSE 0 END) as time_expired
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
    """)
    test_stats = cursor.fetchone()
    
    print(f"\n[2] 测试码 (test-) 统计")
    print("-" * 60)
    print(f"  总数:          {test_stats['total']}")
    print(f"  状态分布:")
    print(f"    - active:    {test_stats['active']}")
    print(f"    - expired:   {test_stats['expired']}")
    print(f"    - exhausted: {test_stats['exhausted']}")
    print(f"  使用情况:")
    print(f"    - 从未使用:  {test_stats['never_used']}")
    print(f"    - 已使用过:  {test_stats['used']}")
    print(f"    - 总使用次数: {test_stats['total_uses']}")
    print(f"  已过期(时间):  {test_stats['time_expired']}")
    
    # 3. 正式码详细统计
    cursor.execute("""
        SELECT 
            COUNT(*) as total,
            SUM(CASE WHEN status = 'active' THEN 1 ELSE 0 END) as active,
            SUM(CASE WHEN status = 'expired' THEN 1 ELSE 0 END) as expired,
            SUM(CASE WHEN status = 'exhausted' THEN 1 ELSE 0 END) as exhausted,
            SUM(CASE WHEN status = 'revoked' THEN 1 ELSE 0 END) as revoked,
            SUM(use_count) as total_uses,
            SUM(CASE WHEN use_count = 0 THEN 1 ELSE 0 END) as never_used,
            SUM(CASE WHEN use_count > 0 THEN 1 ELSE 0 END) as used,
            SUM(CASE WHEN user_id IS NOT NULL THEN 1 ELSE 0 END) as bound_user,
            SUM(CASE WHEN expires_at < NOW() THEN 1 ELSE 0 END) as time_expired
        FROM verification_keys 
        WHERE key_value LIKE 'clawd-%'
    """)
    clawd_stats = cursor.fetchone()
    
    print(f"\n[3] 正式码 (clawd-) 统计")
    print("-" * 60)
    print(f"  总数:          {clawd_stats['total']}")
    print(f"  状态分布:")
    print(f"    - active:    {clawd_stats['active']}")
    print(f"    - expired:   {clawd_stats['expired']}")
    print(f"    - exhausted: {clawd_stats['exhausted']}")
    print(f"    - revoked:   {clawd_stats['revoked']}")
    print(f"  使用情况:")
    print(f"    - 从未使用:  {clawd_stats['never_used']}")
    print(f"    - 已使用过:  {clawd_stats['used']}")
    print(f"    - 总使用次数: {clawd_stats['total_uses']}")
    print(f"  已绑定用户:    {clawd_stats['bound_user']}")
    print(f"  已过期(时间):  {clawd_stats['time_expired']}")
    
    # 4. 测试码详细列表
    cursor.execute("""
        SELECT key_value, user_id, use_count, max_use_count, status, expires_at, activated_at
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
        ORDER BY use_count DESC, key_value
        LIMIT 30
    """)
    test_keys = cursor.fetchall()
    
    print(f"\n[4] 测试码详细列表 (Top 30)")
    print("-" * 80)
    print(f"  {'密钥':<20} | {'使用':<8} | {'状态':<10} | {'用户ID':<8} | 过期时间")
    print("  " + "-" * 75)
    for row in test_keys:
        exp = row['expires_at'].strftime("%Y-%m-%d") if row['expires_at'] else "无"
        uid = str(row['user_id']) if row['user_id'] else "-"
        print(f"  {row['key_value']:<20} | {row['use_count']}/{row['max_use_count']:<5} | {row['status']:<10} | {uid:<8} | {exp}")
    
    # 5. 正式码详细列表
    cursor.execute("""
        SELECT key_value, user_id, use_count, max_use_count, status, expires_at, activated_at, created_at
        FROM verification_keys 
        WHERE key_value LIKE 'clawd-%'
        ORDER BY created_at DESC
    """)
    clawd_keys = cursor.fetchall()
    
    print(f"\n[5] 正式码详细列表 (共 {len(clawd_keys)} 个)")
    print("-" * 80)
    print(f"  {'密钥':<35} | {'使用':<8} | {'状态':<10} | {'用户ID':<8} | 过期时间")
    print("  " + "-" * 75)
    for row in clawd_keys:
        exp = row['expires_at'].strftime("%Y-%m-%d") if row['expires_at'] else "无"
        uid = str(row['user_id']) if row['user_id'] else "-"
        print(f"  {row['key_value']:<35} | {row['use_count']}/{row['max_use_count']:<5} | {row['status']:<10} | {uid:<8} | {exp}")
    
    # 6. 可用统计
    cursor.execute("""
        SELECT 
            SUM(CASE WHEN key_value LIKE 'test-%' THEN 1 ELSE 0 END) as test_available,
            SUM(CASE WHEN key_value LIKE 'clawd-%' THEN 1 ELSE 0 END) as clawd_available
        FROM verification_keys 
        WHERE status = 'active' 
          AND use_count < max_use_count 
          AND (expires_at IS NULL OR expires_at > NOW())
    """)
    available = cursor.fetchone()
    
    print(f"\n[6] 当前可用验证码")
    print("-" * 60)
    print(f"  可用测试码:    {available['test_available']}")
    print(f"  可用正式码:    {available['clawd_available']}")
    
    cursor.close()
    conn.close()
    
    print("\n" + "=" * 80)
    print("  统计完成")
    print("=" * 80)

if __name__ == "__main__":
    main()
