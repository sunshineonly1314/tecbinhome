# -*- coding: utf-8 -*-
import paramiko
import time
import socket
from server_config import SERVER_HOST, SERVER_PASSWORD

host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
print('Connecting...')
try:
    ssh.connect(
        host,
        username=username,
        password=password,
        timeout=30,
        banner_timeout=30,
        auth_timeout=30,
    )
except (socket.timeout, paramiko.SSHException) as e:
    raise SystemExit(f'ERROR: SSH connect failed: {e}')

print('Stopping old service...')
stdin, stdout, stderr = ssh.exec_command('pkill -f "java -jar tecbinai-backend" 2>&1 || true')
stdout.read()
time.sleep(2)

print('Starting new service...')
stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && nohup java -jar tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &')
stdout.read()
time.sleep(5)

print('Checking service status...')
stdin, stdout, stderr = ssh.exec_command('ps aux | grep tecbinai-backend | grep -v grep')
result = stdout.read().decode()
print(result if result else 'No process found!')

print('Checking logs...')
stdin, stdout, stderr = ssh.exec_command('tail -20 /root/tecbinai/logs/app.log 2>&1')
result = stdout.read().decode()
print(result[-1500:] if len(result) > 1500 else result)

ssh.close()
print('Done!')
