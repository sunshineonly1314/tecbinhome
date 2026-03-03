#!/usr/bin/env python
# -*- coding: utf-8 -*-
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

SERVER = SERVER_HOST
USER = 'root'
PASSWD = SERVER_PASSWORD

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER, 22, USER, PASSWD, timeout=30)

# Test MySQL connection with TCP
print('Testing MySQL connection with TCP...')
cmd = "mysql -h 127.0.0.1 -u root -p'sunbingood@123' -e 'SELECT 1;'"
stdin, stdout, stderr = ssh.exec_command(cmd)
exit_code = stdout.channel.recv_exit_status()
out = stdout.read().decode()
err = stderr.read().decode()
print(f'Exit code: {exit_code}')
print(f'Output: {out}')
if err and 'Warning' not in err:
    print(f'Stderr: {err[:300]}')

# Test socket directly
print('\nTrying socket connection...')
cmd = "mysql -u root -p'sunbingood@123' -S /var/run/mysqld/mysqld.sock -e 'SELECT 1;' 2>&1 || mysql -u root -p'sunbingood@123' -e 'SHOW DATABASES;' 2>&1"
stdin, stdout, stderr = ssh.exec_command(cmd)
out = stdout.read().decode()
print(f'Output: {out[:500]}')

# Find MySQL socket
print('\nFinding MySQL socket...')
stdin, stdout, stderr = ssh.exec_command("find /var -name 'mysql*.sock' 2>/dev/null")
print(stdout.read().decode())

ssh.close()
