import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 1. 检查是否已存在 revoke_reason 字段
cursor.execute("SHOW COLUMNS FROM verification_keys LIKE 'revoke_reason'")
exists = cursor.fetchone()

if not exists:
    print('添加 revoke_reason 字段...')
    cursor.execute("""
        ALTER TABLE verification_keys 
        ADD COLUMN revoke_reason VARCHAR(255) DEFAULT NULL COMMENT '撤销原因/自定义消息'
    """)
    conn.commit()
    print('字段添加成功')
else:
    print('revoke_reason 字段已存在')

# 2. 更新 f9b3 秘钥的撤销原因
key_id = 2165
revoke_reason = '主板异常'

cursor.execute("""
    UPDATE verification_keys 
    SET revoke_reason = %s 
    WHERE id = %s
""", (revoke_reason, key_id))
conn.commit()
print(f'已设置秘钥 {key_id} 的撤销原因为: {revoke_reason}')

# 3. 验证
cursor.execute("SELECT key_value, status, revoke_reason FROM verification_keys WHERE id = %s", (key_id,))
row = cursor.fetchone()
print(f'秘钥: {row[0]}')
print(f'状态: {row[1]}')
print(f'撤销原因: {row[2]}')

cursor.close()
conn.close()
