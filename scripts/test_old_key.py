#!/usr/bin/env python3
"""Test if OLD public key can still verify server signature"""
import requests
import hashlib
import hmac
import time
import uuid
import base64
import subprocess
import sys

SIGN_SECRET = "Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure"
KEY = "clawd-1769674487950-ce6306cc"
DEVICE_ID = "test-debug"
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign_data = "%s|%s|%s|%s" % (KEY, DEVICE_ID, timestamp, nonce)
sign = hmac.new(SIGN_SECRET.encode("utf-8"), sign_data.encode("utf-8"), hashlib.sha256).hexdigest()

payload = {
    "key": KEY,
    "deviceId": DEVICE_ID,
    "deviceFingerprint": "test-debug",
    "appVersion": "1.0.0",
    "deviceName": "test-debug",
    "osInfo": "Windows",
    "timestamp": timestamp,
    "nonce": nonce,
    "sign": sign
}

r = requests.post("http://127.0.0.1:8081/api/api/v1/license/verify", json=payload, timeout=10)
data = r.json().get("data", {})

tier = data.get("license", {}).get("tier", "")
expires_at = data.get("license", {}).get("expiresAt", "")
server_time = data.get("serverTime")
signature = data.get("signature", "")

server_sig_bytes = base64.b64decode(signature)
with open("/tmp/server_sig.bin", "wb") as f:
    f.write(server_sig_bytes)

content_str = "true|%s|%sZ|%d" % (tier, expires_at, server_time)
with open("/tmp/sc.txt", "wb") as f:
    f.write(content_str.encode("utf-8"))

# NEW public key (v2-2026-03)
NEW_PUB = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuB00UMEJdP/XxmCJDGC5
x7DsZEJpWG2Gx+p8RmkMsoPh/eiWcwkSrO62Ijg3jrOO5i8UnZGzM1jzDEBdB8G
sg0ADa9LkRHdNTSYpxE2hCyvvSMLfYX4i1yp0ucFO0PTmECMXSTg0/pxTPpI1GwG
K6rqH/3HjytryUlfAI4eRMmn1c2zQimXi49CgXzTMDOY8oTTaqeD7XQtAVCklO1p
gj0FDTjxSFGC9xnXU5ooW9IQXjyW3jZZLbxbgd8elGJD1EUYrHFa1xYF8r5yUr7G
AmoWQ5xD2iEun3ykFZZ1pYso9ybBpPXXp8mIxD5+/JGaYirHpH/7JjKs5aTOCDaO
ZAQIDAQAB
-----END PUBLIC KEY-----"""

# OLD public key (v1-2026-02)
OLD_PUB = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----"""

with open("/tmp/new_pub.pem", "w") as f:
    f.write(NEW_PUB)
with open("/tmp/old_pub.pem", "w") as f:
    f.write(OLD_PUB)

print("Content:", repr(content_str))

p1 = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-verify", "/tmp/new_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/sc.txt"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out1, _ = p1.communicate()
print("NEW key (v2-2026-03):", out1.decode().strip())

p2 = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-verify", "/tmp/old_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/sc.txt"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out2, _ = p2.communicate()
print("OLD key (v1-2026-02):", out2.decode().strip())
