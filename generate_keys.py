#!/usr/bin/env python3
"""
Tecbinai 卡密批量生成工具
生成格式: 每行一个卡号

使用方法:
    python generate_keys.py [数量] [有效天数]
    
示例:
    python generate_keys.py 1000 365
"""

import uuid
import time
import sys
import pymysql
from datetime import datetime, timedelta
from server_config import DB_CONFIG

def generate_key_value():
    """生成卡密值: clawd-{timestamp}-{uuid8}"""
    uid = uuid.uuid4().hex[:8]
    timestamp = int(time.time() * 1000)
    return f"clawd-{timestamp}-{uid}"

def batch_generate_keys(count: int, valid_days: int):
    """批量生成卡密并插入数据库"""
    
    print("=" * 50)
    print("Tecbinai Card Key Generator")
    print("=" * 50)
    print(f"Count: {count}")
    print(f"Valid Days: {valid_days}")
    print("=" * 50)
    
    # 连接数据库
    print("\n[1/4] Connecting to database...")
    try:
        conn = pymysql.connect(**DB_CONFIG)
        cursor = conn.cursor()
        print(f"      Connected to {DB_CONFIG['host']}:{DB_CONFIG['port']}/{DB_CONFIG['database']}")
    except Exception as e:
        print(f"      Error: Cannot connect - {e}")
        return []
    
    # 检查表结构
    print("\n[2/4] Checking table structure...")
    try:
        cursor.execute("DESCRIBE verification_keys")
        columns = [row[0] for row in cursor.fetchall()]
        print(f"      Columns: {', '.join(columns)}")
    except Exception as e:
        print(f"      Error: {e}")
    
    # 生成卡密
    print(f"\n[3/4] Generating {count} keys...")
    # expires_at 设置为 NULL，等待首次激活时自动设置
    created_at = datetime.now()

    keys = []
    key_values = []
    for i in range(count):
        key_value = generate_key_value()
        key_values.append(key_value)
        keys.append((
            None,  # user_id
            key_value,
            None,  # purchase_order_id
            'active',
            None,  # expires_at - 首次激活时自动设置
            created_at
        ))
        
        if (i + 1) % 100 == 0:
            print(f"      Generated {i + 1}/{count}...")
        
        time.sleep(0.001)
    
    print(f"      Done!")
    
    # 插入数据库
    print(f"\n[4/4] Inserting to database...")
    try:
        sql = """
        INSERT INTO verification_keys 
        (user_id, key_value, purchase_order_id, status, expires_at, created_at)
        VALUES (%s, %s, %s, %s, %s, %s)
        """
        
        batch_size = 100
        inserted = 0
        for i in range(0, len(keys), batch_size):
            batch = keys[i:i + batch_size]
            cursor.executemany(sql, batch)
            conn.commit()
            inserted += len(batch)
            print(f"      Inserted {inserted}/{count}...")
        
        print(f"      Done!")
        
    except Exception as e:
        print(f"      Error: {e}")
        conn.rollback()
        return []
    finally:
        cursor.close()
        conn.close()
    
    # 输出结果
    print("\n" + "=" * 50)
    print("SUCCESS!")
    print("=" * 50)
    print(f"Total: {count}")
    print(f"Valid Days: {valid_days} (计算从首次激活开始)")
    print(f"\nSample (first 5):")
    for kv in key_values[:5]:
        print(f"  {kv}")
    print("=" * 50)
    
    # 保存到文件 - 每行一个卡号
    output_file = f"keys_{datetime.now().strftime('%Y%m%d_%H%M%S')}.txt"
    with open(output_file, 'w', encoding='utf-8') as f:
        for kv in key_values:
            f.write(f"{kv}\n")
    
    print(f"\nSaved to: {output_file}")
    
    return key_values

def main():
    count = 1000
    valid_days = 365
    
    if len(sys.argv) >= 2:
        count = int(sys.argv[1])
    if len(sys.argv) >= 3:
        valid_days = int(sys.argv[2])
    
    print(f"\nWill generate {count} keys, valid for {valid_days} days")
    confirm = input("Confirm? (y/n): ").strip().lower()
    if confirm != 'y':
        print("Cancelled")
        return
    
    batch_generate_keys(count, valid_days)

if __name__ == '__main__':
    main()
