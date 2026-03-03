# -*- coding: utf-8 -*-
"""Step 2: 上传前端文件"""
import paramiko
import os

from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD

local_dist = r'd:\codeknowledge\tecbinaihome\frontend\dist'
remote_dir = '/root/tecbinai/frontend'

print('Connecting...')
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(HOST, username=USERNAME, password=PASSWORD, timeout=30)

# 清空远程目录
print('Cleaning remote directory...')
ssh.exec_command(f'rm -rf {remote_dir}/*')
import time
time.sleep(1)

sftp = ssh.open_sftp()

def upload_dir(local_path, remote_path):
    """递归上传目录"""
    try:
        sftp.stat(remote_path)
    except FileNotFoundError:
        sftp.mkdir(remote_path)
    
    for item in os.listdir(local_path):
        lp = os.path.join(local_path, item)
        rp = f'{remote_path}/{item}'
        if os.path.isfile(lp):
            print(f'  Uploading: {item}')
            sftp.put(lp, rp)
        elif os.path.isdir(lp):
            upload_dir(lp, rp)

print('Uploading frontend files...')
upload_dir(local_dist, remote_dir)

sftp.close()
ssh.close()
print('Frontend files uploaded!')
