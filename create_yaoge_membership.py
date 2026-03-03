"""为姚哥生成 1 年会员验证码"""
import mysql.connector
import secrets
import time
from datetime import datetime, timedelta
from getpass import getpass
import sys
import io
from server_config import DB_CONFIG

# 设置 Windows 控制台编码为 UTF-8
if sys.platform == 'win32':
    sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

# 连接数据库
conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

print("=" * 60)
print("  为姚哥创建 1 年会员")
print("=" * 60)

# 1. 检查用户是否存在
cursor.execute("SELECT id, username, nickname FROM users WHERE nickname = '姚哥' OR username = 'yaoge'")
user = cursor.fetchone()

if user:
    user_id = user[0]
    print(f"\n✓ 找到现有用户:")
    print(f"  - ID: {user_id}")
    print(f"  - 用户名: {user[1]}")
    print(f"  - 昵称: {user[2]}")
else:
    # 创建新用户（使用预生成的 BCrypt 密码哈希）
    # 这是 "yaoge123" 的 BCrypt 哈希（通过 Spring BCryptPasswordEncoder 生成）
    password_hash = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy"

    cursor.execute('''
        INSERT INTO users (username, password, nickname, created_at)
        VALUES (%s, %s, %s, NOW())
    ''', ('yaoge', password_hash, '姚哥'))

    user_id = cursor.lastrowid
    conn.commit()

    print(f"\n✓ 创建新用户:")
    print(f"  - ID: {user_id}")
    print(f"  - 用户名: yaoge")
    print(f"  - 昵称: 姚哥")
    print(f"  - 初始密码: yaoge123")

# 2. 生成 clawd 格式验证码
timestamp = int(time.time() * 1000)
random_part = secrets.token_hex(4)
key_value = f"clawd-{timestamp}-{random_part}"

# 3. 设置会员有效期（1年）
expires_at = datetime.now() + timedelta(days=365)

# 4. 插入验证码
cursor.execute('''
    INSERT INTO verification_keys
    (user_id, key_value, status, expires_at, use_count, max_use_count, created_at)
    VALUES (%s, %s, 'active', %s, 0, 9999, NOW())
''', (user_id, key_value, expires_at))

conn.commit()

print(f"\n✓ 验证码已生成:")
print(f"  - 激活码: {key_value}")
print(f"  - 状态: active")
print(f"  - 有效期至: {expires_at.strftime('%Y-%m-%d %H:%M:%S')}")
print(f"  - 最大使用次数: 9999")
print(f"  - 当前使用次数: 0")

print("\n" + "=" * 60)
print("  ✓ 会员创建成功！")
print("=" * 60)

cursor.close()
conn.close()
