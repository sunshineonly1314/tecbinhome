import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 检查字段是否存在
cursor.execute("SHOW COLUMNS FROM key_devices LIKE 'unbind_at'")
exists = cursor.fetchone()

if not exists:
    print('Adding unbind_at field to key_devices table...')
    
    # 添加 unbind_at 字段
    cursor.execute("""
        ALTER TABLE key_devices 
        ADD COLUMN unbind_at DATETIME DEFAULT NULL COMMENT '解绑时间（用于计算24小时冷却期）'
    """)
    
    # 为已解绑的设备设置 unbind_at
    cursor.execute("""
        UPDATE key_devices 
        SET unbind_at = last_active_at 
        WHERE is_active = FALSE AND unbind_at IS NULL
    """)
    
    # 创建索引
    try:
        cursor.execute("""
            CREATE INDEX idx_key_devices_unbind ON key_devices(key_id, is_active, unbind_at)
        """)
        print('Index created.')
    except Exception as e:
        print(f'Index may already exist: {e}')
    
    conn.commit()
    print('unbind_at field added successfully!')
else:
    print('unbind_at field already exists.')

cursor.close()
conn.close()
