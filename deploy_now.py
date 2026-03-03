# -*- coding: utf-8 -*-
import paramiko
import sys
from server_config import SERVER_HOST, SERVER_PASSWORD

# 服务器信息
host = SERVER_HOST
username = 'root'
password = SERVER_PASSWORD

# 本地文件
jar_file = r'd:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar'
sql_file = r'd:\codeknowledge\tecbinaihome\backend\src\main\resources\db\V17__security_hardening.sql'

print('=== Start Deploy ===')

# 创建 SSH 客户端
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())

print('1. Connecting to server...')
ssh.connect(host, username=username, password=password)
print('   Connected!')

# 创建 SFTP 客户端上传文件
sftp = ssh.open_sftp()

print('2. Uploading JAR file...')
sftp.put(jar_file, '/root/tecbinai/tecbinai-backend-1.0.0.jar')
print('   JAR uploaded!')

print('3. Uploading SQL migration script...')
sftp.put(sql_file, '/root/tecbinai/V17__security_hardening.sql')
print('   SQL uploaded!')

sftp.close()

print('4. Running database migration (V17 security hardening)...')
stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && mysql -u root -psunbingood@123 tecbinai < V17__security_hardening.sql 2>&1')
result = stdout.read().decode()
err = stderr.read().decode()
if result: print(f'   Result: {result}')
if err: print(f'   Warning: {err}')
print('   Database migration done!')

print('5. Restarting service...')
stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && ./restart.sh 2>&1')
result = stdout.read().decode()
print(f'   {result[:800] if len(result) > 800 else result}')

ssh.close()
print('=== Deploy Complete ===')
