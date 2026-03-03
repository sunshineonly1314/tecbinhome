# -*- coding: utf-8 -*-
import paramiko
import sys
from server_config import SERVER_HOST, SERVER_PASSWORD

host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

jar_file = r'd:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar'

print('=' * 50)
print('Deploy: Support QRCode Independent API')
print('=' * 50)

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())

print('\n[1/3] Connecting to server...')
ssh.connect(host, username=username, password=password)
print('  Connected to', host)

sftp = ssh.open_sftp()

print('\n[2/3] Uploading backend JAR...')
sftp.put(jar_file, '/root/tecbinai/tecbinai-backend-1.0.0.jar')
print('  JAR uploaded!')
sftp.close()

print('\n[3/3] Restarting service...')
stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && ./restart.sh 2>&1')
result = stdout.read().decode()
print(f'  {result[:800] if len(result) > 800 else result}')

ssh.close()
print('=' * 50)
print('Deploy Complete!')
print('=' * 50)
