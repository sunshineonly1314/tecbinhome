#!/usr/bin/env python3
import base64
import subprocess
import sys

# API response data (from latest test)
valid = True
tier = "basic"
expires_at = "2027-01-29T16:14:43"
server_time = 1772455486356
signature = "P1RKWsekLBbOA3hLJH74mMDDeBV/vSYldOPBZ9hLMEWEkeghlOMsfUYUXIjzcXL7a8MynkvsRPfO3xJnhAlrknh5UT8sBiGxbJGN2KIts26YBqEWKkVPPK/nvVmvziSDw9DfT45KrX0MxWau0Xyxklt4MATkNOcNlOPVDGwXBLP9t/plkzfvpJHBAQ2kKVuajrWJ70QZZLS5MDxdBeaKuIdvyDuCv5e7X7Nb3J81gwz3s8VMbodF3CrY966rDfLuJ/QD0Ihozsw7Fm5X1/ECuw5YXG4IeQTPcQinePNb0IRoQ+jaz06xrPUNo6ykIk8NRF3F8W3YkDK/cQFCv86KaA=="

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

formats = [
    ("true|basic|2027-01-29T16:14:43Z|%d" % server_time, "Java true + Z"),
    ("true|basic|2027-01-29T16:14:43|%d" % server_time, "no Z"),
    ("true|basic|2027-01-29T08:14:43Z|%d" % server_time, "UTC-8"),
]

print("Server expiresAt:", expires_at)
print("serverTime:", server_time)
print()

for content, desc in formats:
    with open("/tmp/content.txt", "w") as f:
        f.write(content)

    result = subprocess.run(
        ["openssl", "dgst", "-sha256", "-verify", "/tmp/pubkey.pem", "-signature", "/tmp/sig.bin", "/tmp/content.txt"],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE
    )
    status = "PASS" if result.returncode == 0 else "FAIL"
    print("%s: %s -> %s" % (status, desc, content))
