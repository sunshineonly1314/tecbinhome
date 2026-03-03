import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# clawd 卡券统计
cursor.execute('''
    SELECT 
        COUNT(*) as total,
        SUM(CASE WHEN status='active' THEN 1 ELSE 0 END) as active_cnt,
        SUM(CASE WHEN status='exhausted' THEN 1 ELSE 0 END) as exhausted_cnt,
        SUM(CASE WHEN status='expired' THEN 1 ELSE 0 END) as expired_cnt,
        SUM(CASE WHEN expires_at < NOW() THEN 1 ELSE 0 END) as actually_expired,
        SUM(CASE WHEN use_count >= max_use_count THEN 1 ELSE 0 END) as actually_exhausted
    FROM verification_keys 
    WHERE key_value LIKE 'clawd%'
''')
row = cursor.fetchone()
print("=== clawd 卡券统计 ===")
print(f"总数: {row[0]}")
print(f"状态active: {row[1]}")
print(f"状态exhausted: {row[2]}")
print(f"状态expired: {row[3]}")
print(f"实际已过期(时间): {row[4]}")
print(f"实际次数用尽: {row[5]}")

# 检查是否有 cawl 开头的（可能用户打错字）
cursor.execute("SELECT COUNT(*) FROM verification_keys WHERE key_value LIKE 'cawl%'")
cawl_count = cursor.fetchone()[0]
print(f"\n以 'cawl' 开头的卡券: {cawl_count} 个")

# 检查是否有任何 c 开头但不是 clawd 的
cursor.execute("SELECT DISTINCT SUBSTRING(key_value, 1, 10) as prefix FROM verification_keys WHERE key_value LIKE 'c%' LIMIT 10")
prefixes = cursor.fetchall()
print("\nc开头卡券的前缀样例:")
for p in prefixes:
    print(f"  {p[0]}...")

conn.close()
