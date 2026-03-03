#!/usr/bin/env python3
"""Extract public key from process env private key and verify server signature"""
import requests
import hashlib
import hmac
import time
import uuid
import base64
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

print("=== Step 1: Get server response ===")
r = requests.post("http://127.0.0.1:8081/api/api/v1/license/verify", json=payload, timeout=10)
resp = r.json()
data = resp.get("data", {})

print("Full response data keys:", list(data.keys()))
print("valid:", data.get("valid"), type(data.get("valid")))

if not data.get("valid"):
    print("FAILED:", data.get("errorCode"), data.get("errorMessage"))
    sys.exit(1)

license_info = data.get("license", {})
tier = license_info.get("tier", "")
expires_at = license_info.get("expiresAt", "")
server_time = data.get("serverTime")
signature = data.get("signature", "")

print("tier:", tier)
print("expiresAt:", repr(expires_at))
print("serverTime:", server_time)
print("signature:", signature[:40], "...")

print("\n=== Step 2: Extract public key from running process ===")
# Read the private key from the running Java process
p = subprocess.Popen(
    ["bash", "-c", "cat /proc/$(pgrep -f tecbinai-backend)/environ | tr '\\0' '\\n' | grep LICENSE_RSA_PRIVATE_KEY | cut -d= -f2"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
proc_key, err = p.communicate()
proc_key = proc_key.decode().strip()
print("Process key length:", len(proc_key))
print("Process key starts:", proc_key[:30])

# Write as PEM format private key
pem_priv = "-----BEGIN PRIVATE KEY-----\n"
# Split into 64-char lines
for i in range(0, len(proc_key), 64):
    pem_priv += proc_key[i:i+64] + "\n"
pem_priv += "-----END PRIVATE KEY-----\n"

with open("/tmp/proc_priv.pem", "w") as f:
    f.write(pem_priv)

# Extract public key from private key
p = subprocess.Popen(
    ["openssl", "rsa", "-in", "/tmp/proc_priv.pem", "-pubout", "-out", "/tmp/proc_pub.pem"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out, err = p.communicate()
print("Public key extraction:", "OK" if p.returncode == 0 else "FAILED: " + err.decode())

# Read the extracted public key
with open("/tmp/proc_pub.pem") as f:
    extracted_pub = f.read()
print("Extracted public key:\n", extracted_pub)

print("\n=== Step 3: Self-sign and verify test ===")
# First, test that we can sign and verify with this key pair
test_content = "true|basic|2027-01-29T16:14:43Z|1772456564009"
p = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-sign", "/tmp/proc_priv.pem"],
    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
test_sig, err = p.communicate(test_content.encode("utf-8"))
print("Self-sign OK:", p.returncode == 0)

with open("/tmp/test_sig.bin", "wb") as f:
    f.write(test_sig)
with open("/tmp/test_content.txt", "wb") as f:
    f.write(test_content.encode("utf-8"))

p = subprocess.Popen(
    ["openssl", "dgst", "-sha256", "-verify", "/tmp/proc_pub.pem", "-signature", "/tmp/test_sig.bin", "/tmp/test_content.txt"],
    stdout=subprocess.PIPE, stderr=subprocess.PIPE
)
out, err = p.communicate()
print("Self-verify:", out.decode().strip())

print("\n=== Step 4: Verify server signature with extracted public key ===")
server_sig_bytes = base64.b64decode(signature)
with open("/tmp/server_sig.bin", "wb") as f:
    f.write(server_sig_bytes)

# Try all possible content format variations
variations = [
    "true|%s|%sZ|%d" % (tier, expires_at, server_time),
    "true|%s|%s|%d" % (tier, expires_at, server_time),
    "true|%s|%s.000Z|%d" % (tier, expires_at, server_time),
    "True|%s|%sZ|%d" % (tier, expires_at, server_time),
    "True|%s|%s|%d" % (tier, expires_at, server_time),
]

for content_str in variations:
    with open("/tmp/server_content.txt", "wb") as f:
        f.write(content_str.encode("utf-8"))

    p = subprocess.Popen(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/proc_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/server_content.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    out, err = p.communicate()
    result = out.decode().strip()
    if "Verified OK" in result:
        print("MATCH: %s -> %s" % (repr(content_str), result))
    else:
        print("FAIL:  %s -> %s" % (repr(content_str), result))

print("\n=== Step 5: Check if signature is even valid base64 ===")
print("Signature base64 length:", len(signature))
print("Decoded signature length:", len(server_sig_bytes))
print("Expected RSA-2048 signature length: 256 bytes")
