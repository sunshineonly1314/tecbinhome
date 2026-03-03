#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
更新 test- 开头的测试码：
- 设置 max_use_count = 100
- 重置状态为 active
- 重置使用次数为 0
"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

def main():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor()
    
    # 1. 先查看当前 test- 卡券状态
    cursor.execute("""
        SELECT COUNT(*) as total,
               SUM(CASE WHEN status='active' THEN 1 ELSE 0 END) as active_cnt,
               SUM(CASE WHEN status='exhausted' THEN 1 ELSE 0 END) as exhausted_cnt,
               SUM(CASE WHEN status='expired' THEN 1 ELSE 0 END) as expired_cnt
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
    """)
    row = cursor.fetchone()
    print("=== 更新前 test- 卡券状态 ===")
    print(f"总数: {row[0]}")
    print(f"active: {row[1]}, exhausted: {row[2]}, expired: {row[3]}")
    
    if row[0] == 0:
        print("\n没有找到 test- 开头的卡券！")
        return
    
    # 2. 执行更新
    cursor.execute("""
        UPDATE verification_keys 
        SET use_count = 0, 
            max_use_count = 100, 
            status = 'active'
        WHERE key_value LIKE 'test-%'
    """)
    updated_count = cursor.rowcount
    conn.commit()
    
    print(f"\n=== 更新完成 ===")
    print(f"已更新 {updated_count} 个 test- 卡券")
    print(f"- use_count 重置为 0")
    print(f"- max_use_count 设置为 100")
    print(f"- status 设置为 active")
    
    # 3. 验证更新结果
    cursor.execute("""
        SELECT COUNT(*) as total,
               SUM(CASE WHEN status='active' THEN 1 ELSE 0 END) as active_cnt,
               MIN(max_use_count) as min_max,
               MAX(max_use_count) as max_max
        FROM verification_keys 
        WHERE key_value LIKE 'test-%'
    """)
    row = cursor.fetchone()
    print(f"\n=== 更新后状态 ===")
    print(f"总数: {row[0]}, active: {row[1]}")
    print(f"max_use_count 范围: {row[2]} ~ {row[3]}")
    
    cursor.close()
    conn.close()

if __name__ == '__main__':
    main()
