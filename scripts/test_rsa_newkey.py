#!/usr/bin/env python3
"""Verify server RSA signature using the NEW public key (v2-2026-03)"""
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

# NEW public key (v2-2026-03, derived from .env private key MIIEvg...)
NEW_PUB_KEY = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAuB00UMEJdP/XG3e+nqUH
4V8Kx3Bj2TjKOMbs8MqA0gMsKMDPDC0AyVWawUDkzJMfR1d1DVGAebzho5sVqcXt
pjzc/wx0mh9hfkCVD0vTsUsPgRT+0u+a3xt7WDLm5cVjryFGPUSk/bt9CXBg/sZo
kH7KZkO+NSmwmSHm6L8M0B4S+REfx5z8v46jFpiMRLcNGxuM2i1+EEFbQxibVRNR
w63UnrHFKVETjWRKA5rgPN1ASlLz/wn7Ky4zxBi0flXjuJELkl9m3bVbUxh2t5Gb
aVx3xpQjNFdsqVaPYEa53q7HUQP1EBUmr3EZwbmmE98MbpHgvSeliDMk6Lv05tQj
pQIDAQAB
-----END PUBLIC KEY-----"""

# OLD public key (v1-2026-02, derived from restart.sh old private key MIIEvQ...)
OLD_PUB_KEY = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkDtHShdtjfCopovpCcIR
hiyFHopWsclr+7JQ+c4Iz2NIdWrCoAkSUTSp24fJXmVQh27m8Eq9JvGX/wMpQ8H6
++IpO06BXCyk1gYqf8Qqa6CdGMQ0aygCq6aTebQQqDBGICH7u985fkdTRDz62xyG
UbYKIJPZkRycZCGZ5pMvwhxKcSZ6ifpGuBhAlxLqHpax9sUgstWWBOMWEr7SpbL0
BE081ASxkXuQSSGDQFQzUZ98ZoVoYOmneIjU/6JHOAhLDA1R9qEy7KKpb3FV0DQm
PWgG9tgLZk1M7yp3xitO98ZrMtWLmNNPUtQvfM1vlvRI7It0BoGVnPq5P+9dvzmS
nQIDAQAB
-----END PUBLIC KEY-----"""

print("\n=== Server signature verification ===")
server_sig_bytes = base64.b64decode(signature)

# Java buildSignContent() uses:
#   String.format("%s|%s|%s|%d", valid, tier, expiresAt_ISO_INSTANT, serverTime)
# - valid: Java Boolean.toString() -> "true" (lowercase)
# - expiresAt: ISO_INSTANT format adds Z suffix -> "2027-01-29T16:14:43Z"
# The JSON response returns expiresAt WITHOUT Z, but the sign content uses ISO_INSTANT WITH Z

# Try multiple content format variations
variations = [
    ("true|%s|%sZ|%d" % (tier, expires_at, server_time), "with Z suffix"),
    ("true|%s|%s|%d" % (tier, expires_at, server_time), "without Z suffix"),
    ("true|%s|%s.000Z|%d" % (tier, expires_at, server_time), "with .000Z suffix"),
]

with open("/tmp/server_sig.bin", "wb") as f:
    f.write(server_sig_bytes)
with open("/tmp/new_pub.pem", "w") as f:
    f.write(NEW_PUB_KEY)
with open("/tmp/old_pub.pem", "w") as f:
    f.write(OLD_PUB_KEY)

for content_str, desc in variations:
    print("\nTrying: %s -> %s" % (desc, repr(content_str)))

    with open("/tmp/server_content.txt", "wb") as f:
        f.write(content_str.encode("utf-8"))

    # Test with NEW public key
    p = subprocess.Popen(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/new_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/server_content.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    out, err = p.communicate()
    result = out.decode().strip()
    print("  NEW key: %s" % result)

    if "Verified OK" in result:
        print("\n=== SUCCESS: Server signature verified with NEW public key! ===")
        print("Content format: %s" % desc)
        sys.exit(0)

    # Test with OLD public key
    p = subprocess.Popen(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/old_pub.pem", "-signature", "/tmp/server_sig.bin", "/tmp/server_content.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    out, err = p.communicate()
    result = out.decode().strip()
    print("  OLD key: %s" % result)

    if "Verified OK" in result:
        print("\n=== WARNING: Server is STILL using OLD private key! ===")
        sys.exit(1)

print("\n=== ALL VARIATIONS FAILED ===")
print("Need to check what exact content the Java server signs")
