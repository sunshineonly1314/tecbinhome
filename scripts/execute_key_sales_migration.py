"""
执行 V9 迁移：创建授权码销售记录表
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import io
sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

import mysql.connector

def execute_migration():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor()
    
    try:
        # 创建表
        print("创建 key_sales 表...")
        cursor.execute("""
            CREATE TABLE IF NOT EXISTS key_sales (
                id BIGINT PRIMARY KEY AUTO_INCREMENT,
                key_value VARCHAR(128) NOT NULL COMMENT '授权码',
                
                -- 销售信息
                sale_price DECIMAL(10,2) NOT NULL COMMENT '实际售价（元）',
                original_price DECIMAL(10,2) DEFAULT 88.00 COMMENT '原价（元）',
                discount_rate DECIMAL(3,2) DEFAULT 1.00 COMMENT '折扣率（0.5=半价）',
                
                -- 客户信息
                customer_name VARCHAR(64) COMMENT '客户昵称/备注',
                customer_contact VARCHAR(128) COMMENT '客户联系方式（微信/QQ/手机）',
                
                -- 渠道信息
                channel ENUM('xianyu', 'wechat', 'direct', 'other') DEFAULT 'direct' COMMENT '销售渠道',
                order_id VARCHAR(128) COMMENT '外部订单号',
                
                -- 备注
                remark TEXT COMMENT '备注说明',
                
                -- 时间
                sold_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '售出时间',
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
                
                INDEX idx_key_value (key_value),
                INDEX idx_sold_at (sold_at),
                INDEX idx_channel (channel)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='授权码销售记录表'
        """)
        print("✓ 表创建成功")
        
        # 检查是否已存在记录
        cursor.execute("SELECT COUNT(*) FROM key_sales WHERE key_value = 'clawd-1770272798234-1gr85xei'")
        count = cursor.fetchone()[0]
        
        if count == 0:
            # 插入首条销售记录
            print("插入销售记录...")
            cursor.execute("""
                INSERT INTO key_sales (key_value, sale_price, original_price, discount_rate, customer_name, channel, remark, sold_at)
                VALUES (%s, %s, %s, %s, %s, %s, %s, NOW())
            """, (
                'clawd-1770272798234-1gr85xei',
                44.00,      # 半价 88/2
                88.00,      # 原价
                0.50,       # 半价
                '大哥',     # 客户备注
                'direct',   # 直销
                '首单半价优惠，直接联系成交'
            ))
            conn.commit()
            print("✓ 销售记录插入成功")
        else:
            print("✓ 记录已存在，跳过插入")
        
        # 显示当前所有销售记录
        print("\n当前销售记录:")
        print("-" * 80)
        cursor.execute("""
            SELECT id, key_value, sale_price, original_price, discount_rate, customer_name, channel, sold_at
            FROM key_sales ORDER BY sold_at DESC
        """)
        rows = cursor.fetchall()
        for row in rows:
            print(f"  ID: {row[0]}")
            print(f"  授权码: {row[1]}")
            print(f"  售价: ¥{row[2]} (原价 ¥{row[3]}, {float(row[4])*100:.0f}% 折扣)")
            print(f"  客户: {row[5]}")
            print(f"  渠道: {row[6]}")
            print(f"  售出时间: {row[7]}")
            print("-" * 80)
        
        print(f"\n✓ 共 {len(rows)} 条销售记录")
        
    finally:
        cursor.close()
        conn.close()

if __name__ == '__main__':
    execute_migration()
