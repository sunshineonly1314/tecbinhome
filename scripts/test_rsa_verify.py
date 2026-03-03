#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
测试 RSA 签名验证
"""
import requests
import hashlib
import hmac
import time
import uuid
import base64

# 服务端签名密钥
KEY = 'clawd-1769674484039-b5fdc25b'
DEVICE_ID = 'debug-rsa-test-' + str(int(time.time()))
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
print("测试 RSA 签名验证")
print("=" * 60)

r = requests.post('https://www.tecbinai.com/api/api/v1/license/verify', json=payload, timeout=10)
data = r.json().get('data', {})

print(f"Valid: {data.get('valid')}")
print(f"Server signature: {data.get('signature', '')[:60]}...")
print(f"Server time: {data.get('serverTime')}")

if data.get('valid') and data.get('signature'):
    try:
        from cryptography.hazmat.primitives import hashes, serialization
        from cryptography.hazmat.primitives.asymmetric import padding
        from cryptography.hazmat.backends import default_backend
        
        # 客户端使用的公钥（来自 clawdbot 代码）
        PUBLIC_KEY = '''-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----'''
        
        # 构建签名内容（与服务端一致）
        license_info = data.get('license', {})
        tier = license_info.get('tier', '')
        expires_at = license_info.get('expiresAt', '')
        
        # 处理时间格式
        if expires_at and not expires_at.endswith('Z'):
            expires_at = expires_at.replace(' ', 'T') + 'Z'
        
        sign_content = f"{data['valid']}|{tier}|{expires_at}|{data['serverTime']}"
        print(f"Sign content: {sign_content}")
        
        # 验证签名
        public_key = serialization.load_pem_public_key(PUBLIC_KEY.encode(), backend=default_backend())
        signature_bytes = base64.b64decode(data['signature'])
        
        public_key.verify(
            signature_bytes,
            sign_content.encode(),
            padding.PKCS1v15(),
            hashes.SHA256()
        )
        print("RSA verification: PASSED!")
        
    except ImportError:
        print("cryptography 库未安装，跳过 RSA 验证")
    except Exception as e:
        print(f"RSA verification: FAILED - {e}")
else:
    print("验证失败或无签名，无法进行 RSA 验证")
