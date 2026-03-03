#!/usr/bin/env python3
"""Patch nginx config: add localhost-only whitelist to admin endpoints."""

CONF = "/etc/nginx/conf.d/obplugins.conf"

with open(CONF, "r") as f:
    content = f.read()

# 1. Replace admin block to add allow/deny
old_admin = """    location /api/admin/ {
        limit_req zone=auth_strict burst=5 nodelay;

        # TODO: Uncomment and set your admin IPs for IP whitelist
        # allow \u4f60\u7684\u529e\u516cIP;
        # deny all;"""

new_admin = """    # === License admin endpoints: localhost only ===
    location /api/api/v1/license/admin/ {
        limit_req zone=auth_strict burst=3 nodelay;

        # Enterprise security: admin only from localhost
        allow 127.0.0.1;
        deny all;

        proxy_pass http://127.0.0.1:8081;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 10s;
        proxy_send_timeout 30s;
        proxy_read_timeout 30s;
    }

    location /api/admin/ {
        limit_req zone=auth_strict burst=5 nodelay;

        # Enterprise security: admin only from localhost
        allow 127.0.0.1;
        deny all;"""

if old_admin in content:
    content = content.replace(old_admin, new_admin)
    with open(CONF, "w") as f:
        f.write(content)
    print("PATCH_OK: admin whitelist applied")
else:
    print("PATCH_SKIP: admin block not found (already patched?)")
