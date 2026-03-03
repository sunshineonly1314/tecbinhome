# -*- coding: utf-8 -*-
"""
Tecbinai 一键部署脚本
上传前后端文件到服务器并重启服务
"""
import paramiko
import os
import time

# 服务器配置
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_DIR = '/root/tecbinai'

# 本地路径
LOCAL_DIR = r'd:\codeknowledge\tecbinaihome'
BACKEND_JAR = os.path.join(LOCAL_DIR, 'backend', 'target', 'tecbinai-backend-1.0.0.jar')
FRONTEND_DIST = os.path.join(LOCAL_DIR, 'frontend', 'dist')

def upload_file(sftp, local_path, remote_path):
    """上传单个文件"""
    print(f'  Uploading: {os.path.basename(local_path)}')
    sftp.put(local_path, remote_path)

def upload_directory(sftp, local_dir, remote_dir, ssh):
    """上传整个目录"""
    # 确保远程目录存在
    try:
        sftp.stat(remote_dir)
    except FileNotFoundError:
        ssh.exec_command(f'mkdir -p {remote_dir}')
        time.sleep(0.5)
    
    for item in os.listdir(local_dir):
        local_path = os.path.join(local_dir, item)
        remote_path = f'{remote_dir}/{item}'
        
        if os.path.isfile(local_path):
            upload_file(sftp, local_path, remote_path)
        elif os.path.isdir(local_path):
            upload_directory(sftp, local_path, remote_path, ssh)

def main():
    print('=' * 50)
    print('Tecbinai Deployment')
    print('=' * 50)
    
    # 检查本地文件
    print('\n[1/5] Checking local files...')
    if not os.path.exists(BACKEND_JAR):
        print(f'ERROR: Backend JAR not found: {BACKEND_JAR}')
        return
    if not os.path.exists(FRONTEND_DIST):
        print(f'ERROR: Frontend dist not found: {FRONTEND_DIST}')
        return
    print('  Backend JAR: OK')
    print('  Frontend dist: OK')
    
    # 连接服务器
    print('\n[2/5] Connecting to server...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)
    sftp = ssh.open_sftp()
    print(f'  Connected to {HOST}')
    
    # 上传后端 JAR
    print('\n[3/5] Uploading backend JAR...')
    remote_jar = f'{REMOTE_DIR}/tecbinai-backend-1.0.0.jar'
    upload_file(sftp, BACKEND_JAR, remote_jar)
    print('  Backend JAR uploaded')
    
    # 上传前端文件
    print('\n[4/5] Uploading frontend files...')
    remote_frontend = f'{REMOTE_DIR}/frontend'
    
    # 先清空远程前端目录
    stdin, stdout, stderr = ssh.exec_command(f'rm -rf {remote_frontend}/*')
    stdout.read()
    
    upload_directory(sftp, FRONTEND_DIST, remote_frontend, ssh)
    print('  Frontend files uploaded')
    
    # 重启服务
    print('\n[5/5] Restarting services...')
    
    # 停止旧服务
    print('  Stopping old service...')
    stdin, stdout, stderr = ssh.exec_command('pkill -9 -f "tecbinai-backend" 2>&1 || true')
    stdout.read()
    time.sleep(2)

    # 启动新服务
    print('  Starting new service...')
    stdin, stdout, stderr = ssh.exec_command(f'cd {REMOTE_DIR} && nohup java -jar -Dspring.profiles.active=prod tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &')
    stdout.read()
    time.sleep(5)
    
    # 检查服务状态
    print('  Checking service status...')
    stdin, stdout, stderr = ssh.exec_command('ps aux | grep tecbinai-backend | grep -v grep | head -1')
    result = stdout.read().decode()
    if 'java' in result:
        print('  Service started successfully!')
    else:
        print('  WARNING: Service may not have started!')
    
    # 检查日志
    print('\n  Checking startup logs...')
    stdin, stdout, stderr = ssh.exec_command(f'tail -5 {REMOTE_DIR}/logs/app.log 2>&1')
    log_output = stdout.read().decode()
    if log_output:
        for line in log_output.strip().split('\n')[-3:]:
            print(f'    {line[:80]}')
    
    sftp.close()
    ssh.close()
    
    print('\n' + '=' * 50)
    print('Deployment Complete!')
    print('=' * 50)
    print(f'\nFrontend: https://www.tecbinai.com')
    print(f'Backend:  https://www.tecbinai.com/api')

if __name__ == '__main__':
    main()
