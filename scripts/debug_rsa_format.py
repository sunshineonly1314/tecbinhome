#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
调试 RSA 签名格式
对比服务端返回的 expiresAt 格式与签名时使用的格式
"""
import requests
import hashlib
import hmac
import time
import uuid
import base64

SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'
KEY = 'clawd-1769674484039-b5fdc25b'

# 使用简单验证接口获取过期时间
print("=" * 60)
print("检查服务端返回的时间格式")
print("=" * 60)

r1 = requests.post(
    'https://www.tecbinai.com/api/api/verify-key',
    json={'key': KEY},
    timeout=10
)
simple_data = r1.json().get('data', {})
print(f"简单验证 expiresAt: {simple_data.get('expiresAt')}")

# 检查 ISO_INSTANT 格式
# Java 的 ISO_INSTANT 格式示例: 2027-01-29T08:14:43Z
# 如果数据库存的是北京时间 2027-01-29T16:14:43
# 用 atZone(UTC) 后得到 2027-01-29T16:14:43Z (不会转换时区，只是标记为UTC)

# 让我看看 JSON 返回的格式
print(f"原始响应: {r1.json()}")

# 测试 ISO_INSTANT 格式生成
from datetime import datetime
local_dt = datetime.strptime("2027-01-29T16:14:43", "%Y-%m-%dT%H:%M:%S")
print(f"\n解析后的 datetime: {local_dt}")
print(f"ISO 格式 (无时区): {local_dt.isoformat()}")
print(f"添加 Z 后缀: {local_dt.isoformat()}Z")

# 检查 Java 的 atZone(UTC).format(ISO_INSTANT) 行为
# LocalDateTime.atZone(ZoneOffset.UTC) 不会转换时间，只是设置时区为 UTC
# 所以 2027-01-29T16:14:43 -> 2027-01-29T16:14:43Z
print(f"\n服务端签名内容格式预测: True|basic|2027-01-29T16:14:43Z|<serverTime>")
