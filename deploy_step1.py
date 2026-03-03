# -*- coding: utf-8 -*-
"""Step 1: 上传后端 JAR"""
import paramiko

from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD

local_jar = r'd:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar'
remote_jar = '/root/tecbinai/tecbinai-backend-1.0.0.jar'

print('Connecting...')
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(HOST, username=USERNAME, password=PASSWORD, timeout=30)

print('Uploading backend JAR...')
sftp = ssh.open_sftp()
sftp.put(local_jar, remote_jar, callback=lambda sent, total: print(f'\r  {sent}/{total} bytes', end='') if sent % (1024*1024) == 0 else None)
print('\nBackend JAR uploaded!')

sftp.close()
ssh.close()
print('Done!')
