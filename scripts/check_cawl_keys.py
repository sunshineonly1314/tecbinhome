#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
检查 cawl/clawd 开头的卡券状态
"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
from datetime import datetime

def main():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor(dictionary=True)
    
    print("=" * 80)
    print("检查 c 开头的卡券状态")
    print("=" * 80)
    
    # 1. 查看所有 c 开头的卡券
    cursor.execute("""
        SELECT key_value, status, use_count, max_use_count, expires_at, created_at, user_id
        FROM verification_keys 
        WHERE key_value LIKE 'c%'
        ORDER BY created_at DESC
    """)
    all_keys = cursor.fetchall()
    
    print(f"\n共找到 {len(all_keys)} 个 c 开头的卡券")
    
    # 2. 按状态统计
    cursor.execute("""
        SELECT status, COUNT(*) as cnt 
        FROM verification_keys 
        WHERE key_value LIKE 'c%'
        GROUP BY status
    """)
    status_stats = cursor.fetchall()
    print("\n按状态分布:")
    for row in status_stats:
        print(f"  {row['status']}: {row['cnt']} 个")
    
    # 3. 查看使用次数用尽的
    cursor.execute("""
        SELECT key_value, status, use_count, max_use_count, expires_at
        FROM verification_keys 
        WHERE key_value LIKE 'c%'
        AND (status = 'exhausted' OR use_count >= max_use_count)
    """)
    exhausted_keys = cursor.fetchall()
    print(f"\n使用次数已用尽的卡券: {len(exhausted_keys)} 个")
    for key in exhausted_keys[:10]:  # 只显示前10个
        print(f"  {key['key_value']}: status={key['status']}, use={key['use_count']}/{key['max_use_count']}")
    if len(exhausted_keys) > 10:
        print(f"  ... 还有 {len(exhausted_keys) - 10} 个")
    
    # 4. 查看已过期的
    now = datetime.now()
    cursor.execute("""
        SELECT key_value, status, expires_at
        FROM verification_keys 
        WHERE key_value LIKE 'c%'
        AND (status = 'expired' OR expires_at < NOW())
    """)
    expired_keys = cursor.fetchall()
    print(f"\n已过期的卡券: {len(expired_keys)} 个")
    for key in expired_keys[:10]:
        print(f"  {key['key_value']}: status={key['status']}, expires={key['expires_at']}")
    if len(expired_keys) > 10:
        print(f"  ... 还有 {len(expired_keys) - 10} 个")
    
    # 5. 查看状态为 active 但实际有问题的
    cursor.execute("""
        SELECT key_value, status, use_count, max_use_count, expires_at
        FROM verification_keys 
        WHERE key_value LIKE 'c%'
        AND status = 'active'
        AND (use_count >= max_use_count OR expires_at < NOW())
    """)
    problem_keys = cursor.fetchall()
    print(f"\n状态为 active 但实际有问题的: {len(problem_keys)} 个")
    for key in problem_keys[:10]:
        issue = []
        if key['use_count'] >= key['max_use_count']:
            issue.append(f"次数用尽({key['use_count']}/{key['max_use_count']})")
        if key['expires_at'] and key['expires_at'] < now:
            issue.append(f"已过期({key['expires_at']})")
        print(f"  {key['key_value']}: {', '.join(issue)}")
    if len(problem_keys) > 10:
        print(f"  ... 还有 {len(problem_keys) - 10} 个")
    
    # 6. 列出所有 c 开头的卡券详情（限前20个）
    print("\n" + "=" * 80)
    print("所有 c 开头卡券详情（最新20个）:")
    print("=" * 80)
    for i, key in enumerate(all_keys[:20], 1):
        exp_status = ""
        if key['expires_at'] and key['expires_at'] < now:
            exp_status = " [已过期!]"
        use_status = ""
        if key['use_count'] >= key['max_use_count']:
            use_status = " [次数用尽!]"
        print(f"{i:2}. {key['key_value']}")
        print(f"    状态: {key['status']}, 使用次数: {key['use_count']}/{key['max_use_count']}{use_status}")
        print(f"    过期时间: {key['expires_at']}{exp_status}")
        print(f"    用户ID: {key['user_id'] or '未绑定'}")
        print()
    
    cursor.close()
    conn.close()

if __name__ == '__main__':
    main()
