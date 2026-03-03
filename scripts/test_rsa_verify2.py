#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
测试 RSA 签名验证 - 检查时区问题
"""
import requests
import hashlib
import hmac
import time
import uuid
import base64
from datetime import datetime

# 服务端签名密钥
KEY = 'clawd-1769674484039-b5fdc25b'
DEVICE_ID = 'new-rsa-check-' + uuid.uuid4().hex[:8]
SIGN_SECRET = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

# 生成签名参数
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign_data = f'{KEY}|{DEVICE_ID}|{timestamp}|{nonce}'
sign = hmac.new(SIGN_SECRET.encode('utf-8'), sign_data.encode('utf-8'), hashlib.sha256).hexdigest()

payload = {
    'key': KEY,
    'deviceId': DEVICE_ID,
    'appVersion': '1.0.0',
    'timestamp': timestamp,
    'nonce': nonce,
    'sign': sign
}

print("=" * 60)
print("测试 RSA 签名验证 - 检查时区问题")
print("=" * 60)

r = requests.post('https://www.tecbinai.com/api/api/v1/license/verify', json=payload, timeout=10)
data = r.json().get('data', {})

print(f"Valid: {data.get('valid')}")
print(f"Server signature: {data.get('signature', '')[:60]}...")
print(f"Server time: {data.get('serverTime')}")

license_info = data.get('license') or {}
print(f"Expires at (raw): {license_info.get('expiresAt') if license_info else 'N/A'}")

if data.get('valid') and data.get('signature'):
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
        
        # 方案1: 直接用返回的 expiresAt + Z
        sign_content_1 = f"{data['valid']}|{tier}|{expires_at_raw}Z|{server_time}"
        
        # 方案2: 将本地时间转为 UTC（假设服务端是 UTC+8）
        if expires_at_raw:
            dt = datetime.strptime(expires_at_raw, "%Y-%m-%dT%H:%M:%S")
            # 减去 8 小时得到 UTC 时间
            from datetime import timedelta
            dt_utc = dt - timedelta(hours=8)
            expires_at_utc = dt_utc.strftime("%Y-%m-%dT%H:%M:%SZ")
        else:
            expires_at_utc = ""
        sign_content_2 = f"{data['valid']}|{tier}|{expires_at_utc}|{server_time}"
        
        print()
        print(f"Sign content 1 (raw+Z): {sign_content_1}")
        print(f"Sign content 2 (UTC-8):  {sign_content_2}")
        
        public_key = serialization.load_pem_public_key(PUBLIC_KEY.encode(), backend=default_backend())
        signature_bytes = base64.b64decode(data['signature'])
        
        # 测试方案1
        try:
            public_key.verify(signature_bytes, sign_content_1.encode(), padding.PKCS1v15(), hashes.SHA256())
            print("RSA verification with raw+Z: PASSED!")
        except Exception as e:
            print(f"RSA verification with raw+Z: FAILED - {type(e).__name__}")
        
        # 测试方案2
        try:
            public_key.verify(signature_bytes, sign_content_2.encode(), padding.PKCS1v15(), hashes.SHA256())
            print("RSA verification with UTC-8: PASSED!")
        except Exception as e:
            print(f"RSA verification with UTC-8: FAILED - {type(e).__name__}")
        
        # 方案3: 试试没有秒的格式
        if expires_at_raw:
            dt = datetime.strptime(expires_at_raw, "%Y-%m-%dT%H:%M:%S")
            dt_utc = dt - timedelta(hours=8)
            # ISO_INSTANT 格式会带毫秒
            expires_at_instant = dt_utc.strftime("%Y-%m-%dT%H:%M:%S") + "Z"
            sign_content_3 = f"{data['valid']}|{tier}|{expires_at_instant}|{server_time}"
            print(f"Sign content 3 (instant): {sign_content_3}")
            try:
                public_key.verify(signature_bytes, sign_content_3.encode(), padding.PKCS1v15(), hashes.SHA256())
                print("RSA verification with instant format: PASSED!")
            except Exception as e:
                print(f"RSA verification with instant format: FAILED - {type(e).__name__}")
        
    except ImportError as e:
        print(f"缺少依赖: {e}")
    except Exception as e:
        print(f"Error: {e}")
