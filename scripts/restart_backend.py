import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import time

# 连接服务器
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD)

print('Connected to server')

# 停止旧进程
print('Stopping old process...')
stdin, stdout, stderr = ssh.exec_command('pkill -f tecbinai-backend || true')
stdout.read()
time.sleep(2)

# 启动新进程
print('Starting backend service...')
start_cmd = 'cd /root/tecbinai && nohup java -jar tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &'
stdin, stdout, stderr = ssh.exec_command(start_cmd)
stdout.read()

print('Waiting for startup (15s)...')
time.sleep(15)

# 检查进程
stdin, stdout, stderr = ssh.exec_command('pgrep -f tecbinai-backend')
pid = stdout.read().decode('utf-8').strip()

if pid:
    print(f'Backend started successfully! PID: {pid}')
else:
    print('ERROR: Backend failed to start!')
    stdin, stdout, stderr = ssh.exec_command('tail -50 /root/tecbinai/logs/app.log')
    print(stdout.read().decode('utf-8'))

ssh.close()
