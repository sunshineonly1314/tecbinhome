# -*- coding: utf-8 -*-
"""
快速上传二维码图片到90服务器（不重启后端）
"""
import paramiko
import os

from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_DIR = '/root/tecbinai/frontend/qrcodes'

LOCAL_FILE = r'd:\codeknowledge\tecbinaihome\frontend\dist\qrcodes\zlq.jpg'

def main():
    print('上传二维码到90服务器...')

    if not os.path.exists(LOCAL_FILE):
        print(f'ERROR: 文件不存在: {LOCAL_FILE}')
        return

    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)
    sftp = ssh.open_sftp()
    print(f'已连接 {HOST}')

    # 确保远程目录存在
    try:
        sftp.stat(REMOTE_DIR)
    except FileNotFoundError:
        ssh.exec_command(f'mkdir -p {REMOTE_DIR}')
        import time
        time.sleep(1)

    remote_path = f'{REMOTE_DIR}/zlq.jpg'
    sftp.put(LOCAL_FILE, remote_path)
    print(f'已上传: zlq.jpg -> {remote_path}')

    # 验证
    stat = sftp.stat(remote_path)
    local_size = os.path.getsize(LOCAL_FILE)
    print(f'本地文件大小: {local_size} bytes')
    print(f'远程文件大小: {stat.st_size} bytes')
    if local_size == stat.st_size:
        print('文件大小一致，上传成功！')
    else:
        print('WARNING: 文件大小不一致！')

    sftp.close()
    ssh.close()
    print('\n完成！二维码已更新到 https://www.obplugins.cn')

if __name__ == '__main__':
    main()
