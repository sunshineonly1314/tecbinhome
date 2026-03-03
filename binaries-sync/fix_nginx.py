#!/usr/bin/env python3
"""Fix nginx config for binaries hosting"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

# Check current config
print('=== Current binaries.conf ===')
stdin, stdout, stderr = client.exec_command('cat /etc/nginx/conf.d/binaries.conf 2>/dev/null')
print(stdout.read().decode()[:500] or 'Not found')

print('\n=== All nginx configs ===')
stdin, stdout, stderr = client.exec_command('ls -la /etc/nginx/conf.d/')
print(stdout.read().decode())

# Create a simple working nginx config
nginx_config = '''# Binaries mirror - simple static hosting
server {
    listen 8888;
    server_name _;
    
    root /data/binaries;
    autoindex on;
    
    location / {
        try_files $uri $uri/ =404;
    }
    
    # Force download for binaries
    location ~ ^/[^/]+/[^/]+/[^.]+$ {
        default_type application/octet-stream;
        add_header Content-Disposition attachment;
    }
}
'''

print('\n=== Writing new config ===')
# Write config via echo
cmd = f"cat > /etc/nginx/conf.d/binaries.conf << 'EOFNGINX'\n{nginx_config}EOFNGINX"
stdin, stdout, stderr = client.exec_command(cmd)
stdout.channel.recv_exit_status()

# Test and reload
print('\n=== Testing nginx ===')
stdin, stdout, stderr = client.exec_command('nginx -t 2>&1')
print(stdout.read().decode())
print(stderr.read().decode())

stdin, stdout, stderr = client.exec_command('systemctl reload nginx')
stdout.channel.recv_exit_status()

# Test access on port 8888
print('\n=== Testing access on port 8888 ===')
stdin, stdout, stderr = client.exec_command('curl -s http://localhost:8888/ordercli/version.txt')
result = stdout.read().decode()
print(f'Version: {result}')

stdin, stdout, stderr = client.exec_command('curl -sI http://localhost:8888/ordercli/0.1.0/darwin-arm64 | head -5')
print(stdout.read().decode())

client.close()
print('Done!')
