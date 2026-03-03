import requests
import time
import hashlib
import hmac
import secrets
import sys

# 配置
key = sys.argv[1] if len(sys.argv) > 1 else 'clawd-1769674484722-b9c95bf2'
device_id = 'test-device-12345678'
timestamp = int(time.time() * 1000)
nonce = secrets.token_hex(8)
sign_key = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure'

# 生成签名
data = f'{key}|{device_id}|{timestamp}|{nonce}'
sign = hmac.new(sign_key.encode(), data.encode(), hashlib.sha256).hexdigest()

# 发送请求
url = 'https://www.tecbinai.com/api/api/v1/license/verify'
payload = {
    'key': key,
    'deviceId': device_id,
    'deviceName': 'Test-Device',
    'osInfo': 'Windows 10.0 Test',
    'appVersion': '1.0.0',
    'timestamp': timestamp,
    'nonce': nonce,
    'sign': sign
}

print('Testing key:', key)
print()

try:
    resp = requests.post(url, json=payload, timeout=30)
    print('Status:', resp.status_code)
    print('Response:', resp.json())
except Exception as e:
    print('Error:', e)
