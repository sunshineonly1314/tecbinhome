#!/usr/bin/env python3
"""Check sync status"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

# Check if running
stdin, stdout, stderr = client.exec_command('ps aux | grep sync.py | grep -v grep | wc -l')
running = int(stdout.read().decode().strip())

if running > 0:
    print('=== Sync is RUNNING ===')
    stdin, stdout, stderr = client.exec_command('tail -15 /var/log/binaries-sync/full_sync.log')
    for line in stdout.read().decode().split('\n'):
        print(''.join(c if ord(c) < 128 else '?' for c in line))
else:
    print('=== Sync COMPLETED ===')

print()
print('=== Tools Status ===')
stdin, stdout, stderr = client.exec_command('ls /data/binaries/')
tools = stdout.read().decode().strip().split('\n')
for tool in tools:
    if tool and not tool.endswith('.json'):
        stdin, stdout, stderr = client.exec_command(f'cat /data/binaries/{tool}/version.txt 2>/dev/null')
        ver = stdout.read().decode().strip() or 'pending'
        stdin, stdout, stderr = client.exec_command(f'ls /data/binaries/{tool}/*/ 2>/dev/null | wc -l')
        files = stdout.read().decode().strip()
        print(f'  {tool}: v{ver} ({files} files)')

print()
print('=== Download Test ===')
stdin, stdout, stderr = client.exec_command('curl -sI http://localhost:8888/ordercli/0.1.0/darwin-arm64 | head -3')
print(stdout.read().decode())

client.close()
