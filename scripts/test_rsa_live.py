#!/usr/bin/env python3
import requests
import hashlib
import hmac
import time
import uuid
import base64
import json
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

print("=== Calling API ===")
r = requests.post("http://127.0.0.1:8081/api/api/v1/license/verify", json=payload, timeout=10)
print("Status:", r.status_code)

resp = r.json()
data = resp.get("data", {})
print("valid:", data.get("valid"))
print("errorCode:", data.get("errorCode"))
print("errorMessage:", data.get("errorMessage"))

if not data.get("valid"):
    print("Verification failed, cannot test RSA")
    sys.exit(1)

license_info = data.get("license", {})
tier = license_info.get("tier", "")
expires_at = license_info.get("expiresAt", "")
server_time = data.get("serverTime")
signature = data.get("signature", "")

print()
print("=== Response data ===")
print("tier:", tier)
print("expiresAt:", expires_at)
print("serverTime:", server_time)
print("signature:", signature[:60] + "...")

# Write public key
PUBLIC_KEY = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----"""

with open("/tmp/pubkey.pem", "w") as f:
    f.write(PUBLIC_KEY)

sig_bytes = base64.b64decode(signature)
with open("/tmp/sig.bin", "wb") as f:
    f.write(sig_bytes)

# Client-side logic from client-rsa-verify.ts:
# if (expiresAt && !expiresAt.endsWith('Z')) {
#     expiresAt = expiresAt.replace(' ', 'T') + 'Z';
# }
# const signContent = `${response.valid}|${tier}|${expiresAt}|${response.serverTime}`;

client_expires = expires_at
if client_expires and not client_expires.endswith("Z"):
    client_expires = client_expires.replace(" ", "T") + "Z"

formats = [
    # What the CLIENT would construct:
    ("true|%s|%s|%d" % (tier, client_expires, server_time), "CLIENT logic (true + appendZ)"),
    # What the SERVER signs (buildSignContent):
    ("true|%s|%s|%d" % (tier, expires_at + "Z", server_time), "SERVER buildSignContent"),
    # Without Z:
    ("true|%s|%s|%d" % (tier, expires_at, server_time), "no Z"),
    # UTC-8 adjusted:
    ("true|%s|2027-01-29T08:14:43Z|%d" % (tier, server_time), "UTC-8 adjusted"),
]

print()
print("=== RSA Signature Verification ===")
for content, desc in formats:
    with open("/tmp/content.txt", "w") as f:
        f.write(content)

    result = subprocess.run(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/pubkey.pem", "-signature", "/tmp/sig.bin", "/tmp/content.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    status = "PASS" if result.returncode == 0 else "FAIL"
    output = result.stdout.decode().strip() if result.stdout else result.stderr.decode().strip()
    print("%s: %s" % (status, desc))
    print("  content: %s" % content)
    print("  openssl: %s" % output)
