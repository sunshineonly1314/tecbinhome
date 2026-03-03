#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
解绑测试设备
"""
import requests
import hashlib
import hmac
import time
import uuid

KEY = 'clawd-1769674484039-b5fdc25b'
SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

# 先获取设备列表
DEVICE_ID = 'admin-unbind-' + uuid.uuid4().hex[:8]
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign_data = f'{KEY}|{DEVICE_ID}|{timestamp}|{nonce}'
sign = hmac.new(SIGN_SECRET.encode('utf-8'), sign_data.encode('utf-8'), hashlib.sha256).hexdigest()

payload = {
    'key': KEY,
    'deviceId': DEVICE_ID,
    'timestamp': timestamp,
    'nonce': nonce,
    'sign': sign
}

print("=" * 60)
print("获取绑定设备列表")
print("=" * 60)

r = requests.post(
    'https://www.tecbinai.com/api/api/v1/license/devices',
    json=payload,
    timeout=10
)

print(f"HTTP Status: {r.status_code}")
data = r.json()
print(f"Response: {data}")

device_data = data.get('data', {})
devices = device_data.get('devices', [])
print(f"\n已绑定设备 ({len(devices)} 个):")
for d in devices:
    print(f"  - {d.get('deviceName')} ({d.get('deviceId')[:20]}...)")
    print(f"    首次绑定: {d.get('firstBindAt')}, 最后活跃: {d.get('lastActiveAt')}")

# 如果需要解绑，取消下面的注释
# if devices:
#     device_to_unbind = devices[0].get('deviceId')
#     print(f"\n解绑设备: {device_to_unbind[:20]}...")
#     
#     timestamp2 = int(time.time() * 1000)
#     nonce2 = uuid.uuid4().hex[:16]
#     sign_data2 = f'{KEY}|{DEVICE_ID}|{timestamp2}|{nonce2}'
#     sign2 = hmac.new(SIGN_SECRET.encode('utf-8'), sign_data2.encode('utf-8'), hashlib.sha256).hexdigest()
#     
#     r2 = requests.post(
#         'https://www.tecbinai.com/api/api/v1/license/unbind',
#         json={
#             'key': KEY,
#             'deviceId': DEVICE_ID,
#             'targetDeviceId': device_to_unbind,
#             'timestamp': timestamp2,
#             'nonce': nonce2,
#             'sign': sign2
#         },
#         timeout=10
#     )
#     print(f"解绑结果: {r2.json()}")
