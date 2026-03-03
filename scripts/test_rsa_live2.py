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
import os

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
resp = r.json()
data = resp.get("data", {})

if not data.get("valid"):
    print("FAILED:", data.get("errorCode"), data.get("errorMessage"))
    sys.exit(1)

license_info = data.get("license", {})
tier = license_info.get("tier", "")
expires_at = license_info.get("expiresAt", "")
server_time = data.get("serverTime")
signature = data.get("signature", "")

print("tier:", tier)
print("expiresAt:", expires_at)
print("serverTime:", server_time)
print("signature length:", len(signature))

# Test using openssl directly with pipe (no file, to avoid newline issues)
PRIV_KEY = """-----BEGIN PRIVATE KEY-----
MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQCQO0dKF22N8Kim
i+kJwhGGLIUeilaxyWv7slD5zgjPY0h1asKgCRJRNKnbh8leZVCHbubwSr0m8Zf/
AylDwfr74ik7ToFcLKTWBip/xCproJ0YxDRrKAKrppN5tBCoMEYgIfu73zl+R1NE
PPrbHIZRtgogk9mRHJxkIZnmky/CHEpxJnqJ+ka4GECXEuoelrH2xSCy1ZYE4xYS
vtKlsvQETTzUBLGRe5BJIYNAVDNRn3xmhWhg6ad4iNT/okc4CEsMDVH2oTLsoqlv
cVXQNCY9aAb22AtmTUzvKnfGK073xmsy1YuY009S1C98zW+W9Ejsi3QGgZWc+rk/
712/OZKdAgMBAAECggEADgIn6CcS3aqeYsCrg2ZdN9wqmL8EcROYYJOe4EhV3Div
ILJcEVmYNRlplvgfA4NRGTpZBUUpDneAFQVcVGeqhhze9tLm5wox/1SNe6fUm+v3
XiCuW6sA6WWOJM+rn35CzVunnMVvStfIG1RV5AKm/BgzbxsVEk5GVUZbMYUhqhda
guKzJ/bIjL9RyLR7xuAEP3mwZBURkyk4UCURvXs/WzSHcW0O1Um5fNTCz4qfTdLT
2JyveErX0R/rdZdBbF3oWJ4YoI9Mmi0n7pGwK31VH3kRnXl4zfVSn99tlfPWVyMe
840tghv4fbcBfpE6ccdDf/ptaN/qLX0D4lkVCPLQsQKBgQDBQoZxi3mnQArGMl1Z
O1I8mt3IWOeGuPA+o9iACBUJnGnpg5ACjhZ6Ee4rFmj6HP6wfdN7LOEFP2M7Ma1n
PjRMiHDaQltHVKznnADiYHeLo9vBTESUcieUuJ0yfeo3mFXpkwaVVu3V9DQuEp9k
ZDMFsd5fvBzQMg315OO91Cz3jQKBgQC/Dhmfp9glyXrhgJRyZdrPU+xB1AEd793o
rqkdb1YIJjIlwjvIyhTUefkh9RMYnFsmzg8jsKNE2PcVuhmiSTnZRVhtqdbkFXN3
IaEGbW8jh/RqAHqeXEcT0Ah4osdjhv7tFLAaHFArXmJDDFdoagRD6coxGt9lFqjc
CP3BCWj7UQKBgEhZtmlVtPKHSEFQ45+fVLc5pyP1HKBUJiTdRBUScYXKl+ADD+vU
89c5VTeuSRixuCusv3qSn59OTsD/ZRKMuBmaztz3EKMQsTZ4MeCOCtMtQf0Ip3gH
kIfd4YPgncm4bxlloIZSJ/H8XXiOIjv8QxmzsDOZAhRzWMSgrx4HC9qVAoGBAKF9
JpV3xtCxy+b9yvwjMd9bHXDK5SLL1DNQJuwVZo++0VZvJh9jCFZMvxM/1qNPzhAv
zkYpkOepyLgZtH8jC/2lisgu7c+efhmtWDFZoL5UtXg/7WUbtIx/pBlr5cMvoRz+
BpgbZHwz7DSmIt/D9NT+sQPupfMJQzOxeeOHs6/xAoGAGlbsfbQJKevfeF026NXy
k3lcX8G59FMD91AnEAszz4dnwJ75W2+8dXekyctQ0k/5wSoPZI57BD8kweD3zQEM
LtbTNnRDiHNSseqQlSl2+AZyKbd9xIjIX8dwxCmFoGCHju5DtP2iKY7JJciB3djZ
8st0SrT+II+L5CAFoGBkZjY=
-----END PRIVATE KEY-----"""

PUB_KEY = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----"""

# First test: can we sign and verify ourselves?
print("\n=== Self sign/verify test ===")
test_content = "true|basic|2027-01-29T16:14:43Z|1772455618510"
with open("/tmp/priv.pem", "w") as f:
    f.write(PRIV_KEY)
with open("/tmp/pub.pem", "w") as f:
    f.write(PUB_KEY)

# Sign with openssl
p = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-sign", "/tmp/priv.pem"],
    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
my_sig, err = p.communicate(test_content.encode("utf-8"))
print("Self-sign OK:", p.returncode == 0)

# Verify self-signed
with open("/tmp/my_sig.bin", "wb") as f:
    f.write(my_sig)
with open("/tmp/my_content.txt", "wb") as f:
    f.write(test_content.encode("utf-8"))

p2 = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-verify", "/tmp/pub.pem", "-signature", "/tmp/my_sig.bin", "/tmp/my_content.txt"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out, err = p2.communicate()
print("Self-verify:", out.decode().strip())

# Now test the server signature
print("\n=== Server signature verification ===")
server_sig_bytes = base64.b64decode(signature)
with open("/tmp/server_sig.bin", "wb") as f:
    f.write(server_sig_bytes)

# Try different content strings
content_str = "true|%s|%sZ|%d" % (tier, expires_at, server_time)
print("Content to verify:", repr(content_str))

with open("/tmp/server_content.txt", "wb") as f:
    f.write(content_str.encode("utf-8"))

p3 = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-verify", "/tmp/pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/server_content.txt"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out, err = p3.communicate()
print("Server verify:", out.decode().strip())

# Check if maybe openssl adds a trailing newline when reading from file
# Let's try echo -n piped
p4 = subprocess.Popen(
    "echo -n '%s' | openssl dgst -sha256 -verify /tmp/pub.pem -signature /tmp/server_sig.bin" % content_str,
    shell=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out, err = p4.communicate()
print("Server verify (pipe):", out.decode().strip())

# Also check the Java signing env var
print("\n=== Environment check ===")
env_key = os.environ.get("LICENSE_RSA_PRIVATE_KEY", "NOT SET")
print("Env key starts with:", env_key[:30] if env_key != "NOT SET" else "NOT SET")
print("Env key ends with:", env_key[-30:] if env_key != "NOT SET" else "NOT SET")
print("Env key length:", len(env_key) if env_key != "NOT SET" else 0)

# Expected key length (from restart.sh):
expected = "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQCQO0dKF22N8Kimi+kJwhGGLIUeilaxyWv7slD5zgjPY0h1asKgCRJRNKnbh8leZVCHbubwSr0m8Zf/AylDwfr74ik7ToFcLKTWBip/xCproJ0YxDRrKAKrppN5tBCoMEYgIfu73zl+R1NEPPrbHIZRtgogk9mRHJxkIZnmky/CHEpxJnqJ+ka4GECXEuoelrH2xSCy1ZYE4xYSvtKlsvQETTzUBLGRe5BJIYNAVDNRn3xmhWhg6ad4iNT/okc4CEsMDVH2oTLsoqlvcVXQNCY9aAb22AtmTUzvKnfGK073xmsy1YuY009S1C98zW+W9Ejsi3QGgZWc+rk/712/OZKdAgMBAAECggEADgIn6CcS3aqeYsCrg2ZdN9wqmL8EcROYYJOe4EhV3DivILJcEVmYNRlplvgfA4NRGTpZBUUpDneAFQVcVGeqhhze9tLm5wox/1SNe6fUm+v3XiCuW6sA6WWOJM+rn35CzVunnMVvStfIG1RV5AKm/BgzbxsVEk5GVUZbMYUhqhdaguKzJ/bIjL9RyLR7xuAEP3mwZBURkyk4UCURvXs/WzSHcW0O1Um5fNTCz4qfTdLT2JyveErX0R/rdZdBbF3oWJ4YoI9Mmi0n7pGwK31VH3kRnXl4zfVSn99tlfPWVyMe840tghv4fbcBfpE6ccdDf/ptaN/qLX0D4lkVCPLQsQKBgQDBQoZxi3mnQArGMl1ZO1I8mt3IWOeGuPA+o9iACBUJnGnpg5ACjhZ6Ee4rFmj6HP6wfdN7LOEFP2M7Ma1nPjRMiHDaQltHVKznnADiYHeLo9vBTESUcieUuJ0yfeo3mFXpkwaVVu3V9DQuEp9kZDMFsd5fvBzQMg315OO91Cz3jQKBgQC/Dhmfp9glyXrhgJRyZdrPU+xB1AEd793orqkdb1YIJjIlwjvIyhTUefkh9RMYnFsmzg8jsKNE2PcVuhmiSTnZRVhtqdbkFXN3IaEGbW8jh/RqAHqeXEcT0Ah4osdjhv7tFLAaHFArXmJDDFdoagRD6coxGt9lFqjcCP3BCWj7UQKBgEhZtmlVtPKHSEFQ45+fVLc5pyP1HKBUJiTdRBUScYXKl+ADD+vU89c5VTeuSRixuCusv3qSn59OTsD/ZRKMuBmaztz3EKMQsTZ4MeCOCtMtQf0Ip3gHkIfd4YPgncm4bxlloIZSJ/H8XXiOIjv8QxmzsDOZAhRzWMSgrx4HC9qVAoGBAKF9JpV3xtCxy+b9yvwjMd9bHXDK5SLL1DNQJuwVZo++0VZvJh9jCFZMvxM/1qNPzhAvzkYpkOepyLgZtH8jC/2lisgu7c+efhmtWDFZoL5UtXg/7WUbtIx/pBlr5cMvoRz+BpgbZHwz7DSmIt/D9NT+sQPupfMJQzOxeeOHs6/xAoGAGlbsfbQJKevfeF026NXyk3lcX8G59FMD91AnEAszz4dnwJ75W2+8dXekyctQ0k/5wSoPZI57BD8kweD3zQEMLtbTNnRDiHNSseqQlSl2+AZyKbd9xIjIX8dwxCmFoGCHju5DtP2iKY7JJciB3djZ8st0SrT+II+L5CAFoGBkZjY="
print("Expected key length:", len(expected))
print("Keys match:", env_key == expected if env_key != "NOT SET" else "N/A")
