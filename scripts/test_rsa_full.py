#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
完整测试 RSA 签名验证
"""
import requests
import hashlib
import hmac
import time
import uuid
import base64
import json
from datetime import datetime, timedelta

SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

# 先用不带签名的简单验证接口测试
print("=" * 60)
print("步骤 1: 测试简单验证接口（无签名）")
print("=" * 60)

KEY = 'clawd-1769674484039-b5fdc25b'
r = requests.post(
    'https://www.tecbinai.com/api/api/verify-key',
    json={'key': KEY},
    timeout=10
)
simple_data = r.json().get('data', {})
print(f"简单验证结果: valid={simple_data.get('valid')}, status={simple_data.get('status')}")
print(f"过期时间: {simple_data.get('expiresAt')}")
print()

# 测试带签名的验证接口
print("=" * 60)
print("步骤 2: 测试带签名的验证接口")
print("=" * 60)

# 使用唯一的 device ID
DEVICE_ID = 'rsa-full-test-' + uuid.uuid4().hex[:12]
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign_data = f'{KEY}|{DEVICE_ID}|{timestamp}|{nonce}'
sign = hmac.new(SIGN_SECRET.encode('utf-8'), sign_data.encode('utf-8'), hashlib.sha256).hexdigest()

payload = {
    'key': KEY,
    'deviceId': DEVICE_ID,
    'appVersion': '1.0.0',
    'deviceName': 'RSA Full Test',
    'osInfo': 'Windows Test',
    'timestamp': timestamp,
    'nonce': nonce,
    'sign': sign
}

r = requests.post(
    'https://www.tecbinai.com/api/api/v1/license/verify',
    json=payload,
    timeout=10
)

print(f"HTTP Status: {r.status_code}")
full_response = r.json()
print(f"Response code: {full_response.get('code')}")
print(f"Response message: {full_response.get('message')}")

data = full_response.get('data', {})
print(f"Valid: {data.get('valid')}")
print(f"Error code: {data.get('errorCode')}")
print(f"Error message: {data.get('errorMessage')}")

if data.get('valid'):
    license_info = data.get('license', {})
    print(f"Tier: {license_info.get('tier')}")
    print(f"Expires at: {license_info.get('expiresAt')}")
    print(f"Days remaining: {license_info.get('daysRemaining')}")
    print(f"Server time: {data.get('serverTime')}")
    print(f"Signature: {data.get('signature', '')[:50]}...")
    
    # 验证 RSA 签名
    print()
    print("=" * 60)
    print("步骤 3: 验证 RSA 签名")
    print("=" * 60)
    
    try:
        from cryptography.hazmat.primitives import hashes, serialization
        from cryptography.hazmat.primitives.asymmetric import padding
        from cryptography.hazmat.backends import default_backend
        
        PUBLIC_KEY = '''-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----'''
        
        tier = license_info.get('tier', '')
        expires_at_raw = license_info.get('expiresAt', '')
        server_time = data['serverTime']
        
        # 服务端使用 ISO_INSTANT 格式，需要把 LocalDateTime 转成 UTC
        # 假设服务端在 UTC+8 时区
        print(f"Raw expiresAt: {expires_at_raw}")
        
        # 尝试多种格式
        formats_to_try = []
        
        if expires_at_raw:
            # 1. 原始值 + Z
            formats_to_try.append((f"True|{tier}|{expires_at_raw}Z|{server_time}", "raw+Z"))
            
            # 2. 将本地时间转为 UTC（假设 UTC+8）
            try:
                dt = datetime.strptime(expires_at_raw, "%Y-%m-%dT%H:%M:%S")
                dt_utc = dt - timedelta(hours=8)
                utc_str = dt_utc.strftime("%Y-%m-%dT%H:%M:%SZ")
                formats_to_try.append((f"True|{tier}|{utc_str}|{server_time}", "UTC-8"))
            except:
                pass
        
        public_key = serialization.load_pem_public_key(PUBLIC_KEY.encode(), backend=default_backend())
        signature_bytes = base64.b64decode(data['signature'])
        
        for sign_content, desc in formats_to_try:
            print(f"\n尝试格式 '{desc}': {sign_content}")
            try:
                public_key.verify(signature_bytes, sign_content.encode(), padding.PKCS1v15(), hashes.SHA256())
                print(f"  -> PASSED!")
            except Exception as e:
                print(f"  -> FAILED: {type(e).__name__}")
        
    except ImportError as e:
        print(f"缺少依赖: {e}")
else:
    print("验证失败，无法进行 RSA 测试")
    
    # 如果是设备超限，显示设备信息
    if data.get('errorCode') == 1004:
        print()
        print("提示: 设备数已达上限")
