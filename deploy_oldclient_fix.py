# -*- coding: utf-8 -*-
"""部署旧版客户端设备切换兼容修复"""
import paramiko
from server_config import SERVER_HOST, SERVER_PASSWORD

host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

jar_file = r'd:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar'

print('=== Deploy: Old Client Device Switch Fix ===')

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())

print('1. Connecting to server...')
ssh.connect(host, username=username, password=password)
print('   Connected!')

sftp = ssh.open_sftp()

print('2. Uploading JAR file...')
sftp.put(jar_file, '/root/tecbinai/tecbinai-backend-1.0.0.jar')
print('   JAR uploaded!')

sftp.close()

print('3. Restarting service...')
stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && ./restart.sh 2>&1')
result = stdout.read().decode()
print(f'   {result[:800] if len(result) > 800 else result}')

ssh.close()
print('=== Deploy Complete ===')
