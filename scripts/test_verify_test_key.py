#!/usr/bin/env python3
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import requests
import mysql.connector

# 从数据库获取一个 test- 卡密
conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()
cursor.execute("SELECT key_value FROM verification_keys WHERE key_value LIKE 'test-%' LIMIT 1")
test_key = cursor.fetchone()[0]
conn.close()

print(f"测试卡密: {test_key}")

# 调用验证接口
response = requests.post(
    "https://www.tecbinai.com/api/api/verify-key",
    json={"key": test_key},
    headers={"Content-Type": "application/json"},
    timeout=10
)
print(f"HTTP 状态码: {response.status_code}")
print(f"响应: {response.json()}")
