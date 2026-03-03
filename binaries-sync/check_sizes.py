#!/usr/bin/env python3
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

# 列出所有工具目录
stdin, stdout, stderr = client.exec_command('ls /data/binaries/')
tools = stdout.read().decode().strip().split('\n')

print("Tool Sizes:")
print("-" * 50)

total = 0
for tool in tools:
    if not tool:
        continue
    # 获取 latest 目录下的文件
    cmd = f'ls -lh /data/binaries/{tool}/latest/ 2>/dev/null'
    stdin, stdout, stderr = client.exec_command(cmd)
    out = stdout.read().decode().strip()
    
    # 获取目录大小
    cmd2 = f'du -sh /data/binaries/{tool}/ 2>/dev/null'
    stdin, stdout, stderr = client.exec_command(cmd2)
    size = stdout.read().decode().strip().split('\t')[0] if stdout else 'N/A'
    
    print(f'\n[{tool}] Total: {size}')
    if out:
        for line in out.split('\n'):
            if line and not line.startswith('total'):
                parts = line.split()
                if len(parts) >= 9:
                    fname = parts[-1]
                    fsize = parts[4]
                    print(f'  {fname}: {fsize}')

# 总计
stdin, stdout, stderr = client.exec_command('du -sh /data/binaries/')
total_size = stdout.read().decode().strip()
print(f'\n{"=" * 50}')
print(f'TOTAL: {total_size}')

client.close()
