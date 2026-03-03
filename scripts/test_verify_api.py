#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
测试验证码接口
"""
import requests
import json

# 生产环境 API
API_URL = "https://www.tecbinai.com/api/api/verify-key"

# 从数据库中取一个实际的 clawd 卡密进行测试
test_keys = [
    "clawd-1769674483264-1a332b73",  # 第一个
    "clawd-1769674483280-ae123ef0",  # 第二个
]

print("=" * 60)
print("测试验证码接口")
print("=" * 60)

for key in test_keys:
    print(f"\n测试卡密: {key}")
    try:
        response = requests.post(
            API_URL,
            json={"key": key},
            headers={"Content-Type": "application/json"},
            timeout=10
        )
        print(f"HTTP 状态码: {response.status_code}")
        print(f"响应内容: {response.text}")
    except Exception as e:
        print(f"请求失败: {e}")

print("\n" + "=" * 60)
print("如果上面返回成功，说明接口正常")
print("=" * 60)
