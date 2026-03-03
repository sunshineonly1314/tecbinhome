#!/usr/bin/env python3
"""Update restart.sh to use the new RSA private key from .env"""
import re

# Read new key from .env
with open("/root/tecbinai/.env") as f:
    for line in f:
        if line.startswith("LICENSE_RSA_PRIVATE_KEY="):
            new_key = line.strip().split("=", 1)[1]
            break

# Read restart.sh
with open("/root/tecbinai/restart.sh") as f:
    content = f.read()

# Replace the old key
old_pattern = r'export LICENSE_RSA_PRIVATE_KEY="[^"]*"'
new_value = 'export LICENSE_RSA_PRIVATE_KEY="%s"' % new_key
content = re.sub(old_pattern, new_value, content)

# Write back
with open("/root/tecbinai/restart.sh", "w") as f:
    f.write(content)

print("restart.sh updated")
print("New key starts with:", new_key[:30])
print("New key ends with:", new_key[-30:])
