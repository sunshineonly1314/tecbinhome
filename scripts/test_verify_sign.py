#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
测试带签名的验证接口
"""
import requests
import hashlib
import hmac
import time
import uuid

KEY = 'clawd-1769674484039-b5fdc25b'
DEVICE_ID = 'debug-test-' + str(int(time.time()))

# 服务端使用的签名密钥（完整，不要被 shell 替换）
SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

# 生成签名参数
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]

# HMAC-SHA256 签名
sign_data = f'{KEY}|{DEVICE_ID}|{timestamp}|{nonce}'
sign = hmac.new(SIGN_SECRET.encode('utf-8'), sign_data.encode('utf-8'), hashlib.sha256).hexdigest()

print('=' * 60)
print('测试带签名的验证接口')
print('=' * 60)
print(f'Key: {KEY}')
print(f'Device ID: {DEVICE_ID}')
print(f'Timestamp: {timestamp}')
print(f'Nonce: {nonce}')
print(f'Sign data: {sign_data}')
print(f'Secret key: {SIGN_SECRET}')
print(f'Generated sign: {sign}')
print()

payload = {
    'key': KEY,
    'deviceId': DEVICE_ID,
    'appVersion': '1.0.0',
    'deviceName': 'Debug Test Device',
    'osInfo': 'Windows 10 Test',
    'timestamp': timestamp,
    'nonce': nonce,
    'sign': sign
}

print('Request payload:', payload)
print()

try:
    r = requests.post(
        'https://www.tecbinai.com/api/api/v1/license/verify',
        json=payload,
        timeout=10
    )
    print(f'HTTP Status: {r.status_code}')
    
    data = r.json()
    response_data = data.get('data', {})
    
    print(f"Valid: {response_data.get('valid')}")
    print(f"Error code: {response_data.get('errorCode')}")
    print(f"Error message: {response_data.get('errorMessage')}")
    
    if response_data.get('valid'):
        print(f"License tier: {response_data.get('license', {}).get('tier')}")
        print(f"Expires at: {response_data.get('license', {}).get('expiresAt')}")
        print(f"Signature: {response_data.get('signature', '')[:50]}...")
except Exception as e:
    print(f'Error: {e}')
