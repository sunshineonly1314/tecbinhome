#!/usr/bin/env python3
"""Verify server RSA signature using extracted public key from running process"""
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

print("tier:", tier)
print("expiresAt:", repr(expires_at))
print("serverTime:", server_time)
print("sig len:", len(signature))

server_sig_bytes = base64.b64decode(signature)
with open("/tmp/server_sig.bin", "wb") as f:
    f.write(server_sig_bytes)
print("decoded sig bytes:", len(server_sig_bytes))

# Use the EXTRACTED public key from the running process (already at /tmp/proc_pub.pem)
variations = [
    "true|%s|%sZ|%d" % (tier, expires_at, server_time),
    "true|%s|%s|%d" % (tier, expires_at, server_time),
    "true|%s|%s.000Z|%d" % (tier, expires_at, server_time),
]

for cs in variations:
    with open("/tmp/sc.txt", "wb") as f:
        f.write(cs.encode("utf-8"))
    p = subprocess.Popen(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/proc_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/sc.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    out, err = p.communicate()
    print("%s -> %s" % (repr(cs), out.decode().strip()))
