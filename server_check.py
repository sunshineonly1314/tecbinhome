# -*- coding: utf-8 -*-
import paramiko
from server_config import SERVER_HOST, SERVER_PASSWORD

host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(host, username=username, password=password)

# Kill old processes and check new one
commands = [
    # Kill old java processes, keep only the newest
    "ps aux | grep tecbinai-backend | grep -v grep",
    # Check logs for the new process
    "tail -80 /root/tecbinai/logs/app.log",
]

for cmd in commands:
    print(f'\n>>> {cmd}')
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode()
    err = stderr.read().decode()
    if out: print(out[:2000])
    if err: print(f'STDERR: {err[:500]}')

ssh.close()
