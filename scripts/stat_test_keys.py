# -*- coding: utf-8 -*-
"""
Tecbinai 测试码统计脚本
统计所有 test- 开头的验证码使用情况
"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import io
from datetime import datetime
from collections import defaultdict

# Windows 控制台编码修复
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8', errors='replace')


def get_connection():
    """获取数据库连接"""
    return mysql.connector.connect(**DB_CONFIG)


def stat_test_keys():
    """统计测试码使用情况"""
    conn = get_connection()
    cursor = conn.cursor(dictionary=True)
    
    print("=" * 70)
    print("  Tecbinai 测试码统计报告")
    print("  生成时间:", datetime.now().strftime("%Y-%m-%d %H:%M:%S"))
    print("=" * 70)
    
    # 1. 总体统计
    cursor.execute("""
        SELECT 
            COUNT(*) as total,
            SUM(CASE WHEN status = 'active' THEN 1 ELSE 0 END) as active_cnt,
            SUM(CASE WHEN status = 'expired' THEN 1 ELSE 0 END) as expired_cnt,
            SUM(CASE WHEN status = 'exhausted' THEN 1 ELSE 0 END) as exhausted_cnt,
            SUM(CASE WHEN status = 'revoked' THEN 1 ELSE 0 END) as revoked_cnt,
            SUM(use_count) as total_uses,
            SUM(CASE WHEN use_count = 0 THEN 1 ELSE 0 END) as never_used,
            SUM(CASE WHEN use_count > 0 AND use_count < max_use_count THEN 1 ELSE 0 END) as partially_used,
            SUM(CASE WHEN use_count >= max_use_count THEN 1 ELSE 0 END) as fully_used,
            SUM(CASE WHEN expires_at < NOW() THEN 1 ELSE 0 END) as time_expired
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
    """)
    stats = cursor.fetchone()
    
    print("\n[1] 总体统计")
    print("-" * 50)
    print(f"  测试码总数:        {stats['total']}")
    print(f"  总使用次数:        {stats['total_uses']}")
    print()
    print(f"  按状态分布:")
    print(f"    - active:        {stats['active_cnt']}")
    print(f"    - expired:       {stats['expired_cnt']}")
    print(f"    - exhausted:     {stats['exhausted_cnt']}")
    print(f"    - revoked:       {stats['revoked_cnt']}")
    print()
    print(f"  按使用情况分布:")
    print(f"    - 从未使用:      {stats['never_used']}")
    print(f"    - 部分使用:      {stats['partially_used']}")
    print(f"    - 已用完:        {stats['fully_used']}")
    print(f"    - 已过期:        {stats['time_expired']}")
    
    # 2. 可用测试码统计
    cursor.execute("""
        SELECT COUNT(*) as cnt
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
          AND status = 'active'
          AND use_count < max_use_count
          AND (expires_at IS NULL OR expires_at > NOW())
    """)
    available = cursor.fetchone()['cnt']
    
    print("\n[2] 可用性分析")
    print("-" * 50)
    print(f"  当前可用测试码:    {available}")
    print(f"  不可用测试码:      {stats['total'] - available}")
    
    # 3. 过期时间分布
    cursor.execute("""
        SELECT 
            DATE(expires_at) as exp_date,
            COUNT(*) as cnt
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
          AND expires_at IS NOT NULL
        GROUP BY DATE(expires_at)
        ORDER BY exp_date
    """)
    exp_dist = cursor.fetchall()
    
    print("\n[3] 过期时间分布")
    print("-" * 50)
    now = datetime.now()
    for row in exp_dist:
        exp_date = row['exp_date']
        cnt = row['cnt']
        if exp_date:
            days_diff = (exp_date - now.date()).days
            if days_diff < 0:
                status = "(已过期)"
            elif days_diff == 0:
                status = "(今天)"
            else:
                status = f"(还剩 {days_diff} 天)"
            print(f"  {exp_date} | {cnt:3} 个 {status}")
    
    # 4. 使用次数分布
    cursor.execute("""
        SELECT 
            use_count,
            COUNT(*) as cnt
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
        GROUP BY use_count
        ORDER BY use_count
    """)
    use_dist = cursor.fetchall()
    
    print("\n[4] 使用次数分布")
    print("-" * 50)
    for row in use_dist:
        bar = "#" * min(row['cnt'], 50)
        print(f"  使用 {row['use_count']:3} 次: {row['cnt']:3} 个 {bar}")
    
    # 5. 最近使用的测试码（use_count > 0）
    cursor.execute("""
        SELECT key_value, use_count, max_use_count, status, expires_at
        FROM verification_keys 
        WHERE key_value LIKE 'test-%' AND use_count > 0
        ORDER BY use_count DESC, key_value
        LIMIT 20
    """)
    used_keys = cursor.fetchall()
    
    print("\n[5] 已使用的测试码 (Top 20)")
    print("-" * 50)
    print(f"  {'密钥':<20} | {'使用':<8} | {'状态':<10} | 过期时间")
    print("  " + "-" * 60)
    for row in used_keys:
        exp = row['expires_at'].strftime("%Y-%m-%d") if row['expires_at'] else "无"
        print(f"  {row['key_value']:<20} | {row['use_count']}/{row['max_use_count']:<5} | {row['status']:<10} | {exp}")
    
    # 6. 未使用的测试码
    cursor.execute("""
        SELECT key_value, status, expires_at
        FROM verification_keys 
        WHERE key_value LIKE 'test-%' AND use_count = 0 AND status = 'active'
        ORDER BY expires_at, key_value
        LIMIT 10
    """)
    unused_keys = cursor.fetchall()
    
    print("\n[6] 未使用的测试码 (示例 10 个)")
    print("-" * 50)
    for row in unused_keys:
        exp = row['expires_at'].strftime("%Y-%m-%d %H:%M") if row['expires_at'] else "无"
        print(f"  {row['key_value']} | 过期: {exp}")
    
    cursor.close()
    conn.close()
    
    print("\n" + "=" * 70)
    print("  统计完成")
    print("=" * 70)


def main():
    try:
        print("正在连接数据库...")
        stat_test_keys()
    except mysql.connector.Error as e:
        print(f"数据库错误: {e}")
        sys.exit(1)
    except Exception as e:
        print(f"错误: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()
