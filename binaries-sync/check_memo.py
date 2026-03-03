#!/usr/bin/env python3
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

# 下载 memo tar.gz 并检查内容
cmds = [
    'cd /tmp && curl -sLO https://github.com/antoniorodr/memo/releases/download/v0.3.3/memo-0.3.3.tar.gz',
    'tar -tzf /tmp/memo-0.3.3.tar.gz | head -30',
]

for cmd in cmds:
    print(f'> {cmd}')
    stdin, stdout, stderr = client.exec_command(cmd)
    out = stdout.read().decode()
    err = stderr.read().decode()
    if out:
        print(out)
    if err:
        print(f'STDERR: {err}')
    print()

client.close()
