"""
闲鱼链接上传脚本
从本地 D:\qrcodes\xianyu.txt 读取第一行，写入数据库（每次覆盖）

使用方法:
    python upload_xianyu.py
"""
import pymysql
from datetime import datetime
from server_config import DB_CONFIG

# 读取本地文件第一行
txt_path = r'D:\qrcodes\xianyu.txt'
with open(txt_path, 'r', encoding='utf-8') as f:
    xianyu_url = f.readline().strip()

if not xianyu_url:
    print('错误: xianyu.txt 第一行为空')
    exit(1)

print(f'读取到闲鱼链接: {xianyu_url}')

# 写入数据库（覆盖）
conn = pymysql.connect(**DB_CONFIG)
cur = conn.cursor()

now = datetime.now().strftime('%Y-%m-%d %H:%M:%S')
cur.execute(
    '''INSERT INTO system_config (config_key, config_value, description, updated_at)
       VALUES (%s, %s, %s, %s)
       ON DUPLICATE KEY UPDATE config_value = VALUES(config_value), updated_at = VALUES(updated_at)''',
    ('purchase_xianyu_url', xianyu_url, '闲鱼产品售卖链接', now)
)

conn.commit()

# 验证
cur.execute("SELECT config_value, updated_at FROM system_config WHERE config_key = 'purchase_xianyu_url'")
row = cur.fetchone()
print(f'数据库已更新: value={row[0]}, updated_at={row[1]}')

conn.close()
print('完成!')
