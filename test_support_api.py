# -*- coding: utf-8 -*-
import paramiko
import json
from server_config import SERVER_HOST, SERVER_PASSWORD

host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(host, username=username, password=password)

# Get a valid active key from the database
cmd = "mysql -h 127.0.0.1 -u root -psunbingood@123 tecbinai -N -e \"SELECT key_value, tier, status FROM verification_keys WHERE status='active' LIMIT 3\" 2>/dev/null"
stdin, stdout, stderr = ssh.exec_command(cmd)
out = stdout.read().decode().strip()
print('Active keys from DB:')
print(out)

ssh.close()
