import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import time

# 连接服务器
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=30)

print('Connected to server')

# 1. 检查当前进程
stdin, stdout, stderr = ssh.exec_command('ps aux | grep tecbinai-backend | grep -v grep')
processes = stdout.read().decode('utf-8')
print('Current processes:')
print(processes if processes else '  (none)')

# 2. 强制杀死所有 java 进程（谨慎使用）
print('\nKilling all tecbinai-backend processes...')
stdin, stdout, stderr = ssh.exec_command('pkill -9 -f tecbinai-backend || echo "No process to kill"')
stdout.read()
time.sleep(3)

# 3. 清空旧日志
print('Clearing old logs...')
stdin, stdout, stderr = ssh.exec_command('> /root/tecbinai/logs/app.log')
stdout.read()

# 4. 启动新进程
print('Starting backend service...')
start_cmd = '''
cd /root/tecbinai && \
nohup java -jar -Xms256m -Xmx512m tecbinai-backend-1.0.0.jar \
  --spring.datasource.hikari.maximum-pool-size=5 \
  --spring.datasource.hikari.minimum-idle=2 \
  > logs/app.log 2>&1 &
echo $!
'''
stdin, stdout, stderr = ssh.exec_command(start_cmd)
new_pid = stdout.read().decode('utf-8').strip()
print(f'Started with PID: {new_pid}')

# 5. 等待启动
print('Waiting for startup (20s)...')
time.sleep(20)

# 6. 检查进程
stdin, stdout, stderr = ssh.exec_command('pgrep -f tecbinai-backend')
pid = stdout.read().decode('utf-8').strip()
print(f'Process check: {pid if pid else "NOT RUNNING!"}')

# 7. 检查日志
stdin, stdout, stderr = ssh.exec_command('tail -20 /root/tecbinai/logs/app.log')
logs = stdout.read().decode('utf-8')
print('\nStartup logs:')
print(logs)

ssh.close()
