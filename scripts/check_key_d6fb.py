import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 查找尾号为 d6fb 的秘钥
cursor.execute("""
    SELECT id, key_value, user_id, status, use_count, max_use_count, 
           expires_at, activated_at, revoke_reason, created_at
    FROM verification_keys 
    WHERE key_value LIKE '%d6fb'
""")

results = cursor.fetchall()
if not results:
    print('未找到尾号为 d6fb 的秘钥')
else:
    for row in results:
        print('=' * 50)
        print(f'ID: {row[0]}')
        print(f'Key: {row[1]}')
        print(f'User ID: {row[2]}')
        print(f'Status: {row[3]}')
        print(f'Use count: {row[4]} / {row[5]}')
        print(f'Expires at: {row[6]}')
        print(f'Activated at: {row[7]}')
        print(f'Revoke reason: {row[8]}')
        print(f'Created at: {row[9]}')
        
        # 分析问题
        print('\n--- 问题分析 ---')
        from datetime import datetime
        now = datetime.now()
        
        if row[3] == 'revoked':
            print(f'[X] 秘钥已被撤销，原因: {row[8] or "未指定"}')
        elif row[3] == 'expired':
            print('[X] 秘钥状态为已过期')
        elif row[3] == 'exhausted':
            print('[X] 秘钥使用次数已用尽')
        elif row[6] and row[6] < now:
            print(f'[X] 秘钥已过期 (过期时间: {row[6]})')
        elif row[4] is not None and row[5] is not None and row[4] >= row[5]:
            print(f'[X] 使用次数已达上限 ({row[4]}/{row[5]})')
        elif row[3] == 'active':
            print('[OK] 秘钥状态正常，应该可以使用')
        else:
            print(f'[?] 未知状态: {row[3]}')

cursor.close()
conn.close()
