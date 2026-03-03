#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
检查设备状态
"""
import requests
import hashlib
import hmac
import time
import uuid

KEY = 'clawd-1769674484039-b5fdc25b'
DEVICE_ID = 'check-status-' + uuid.uuid4().hex[:8]
SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign_data = f'{KEY}|{DEVICE_ID}|{timestamp}|{nonce}'
sign = hmac.new(SIGN_SECRET.encode(), sign_data.encode(), hashlib.sha256).hexdigest()

r = requests.post('https://www.tecbinai.com/api/api/v1/license/devices', json={
    'key': KEY, 
    'deviceId': DEVICE_ID, 
    'timestamp': timestamp, 
    'nonce': nonce, 
    'sign': sign
}, timeout=10)

data = r.json().get('data', {})
device_limit = data.get('deviceLimit', 0)
bound_count = data.get('boundCount', 0)
available = device_limit - bound_count

print("=" * 50)
print("当前设备绑定状态")
print("=" * 50)
print(f"设备上限: {device_limit}")
print(f"已绑定数: {bound_count}")
print(f"剩余名额: {available}")
print()
print("已绑定设备:")
for d in data.get('devices', []):
    name = d.get('deviceName') or (d.get('deviceId')[:20] + '...')
    print(f"  - {name}")
print()
if available > 0:
    print(f"[OK] 用户现在可以在新设备上激活了!")
else:
    print(f"[!] 设备名额已满，需要解绑才能在新设备使用")
