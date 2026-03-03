import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=10)

# 获取最新的启动日志和错误
stdin, stdout, stderr = ssh.exec_command('tail -100 /root/tecbinai/logs/app.log', timeout=10)
logs = stdout.read().decode('utf-8')

with open('latest_server_logs.txt', 'w', encoding='utf-8') as f:
    f.write(logs)

print('Logs saved to latest_server_logs.txt')
print('\nLast 50 lines:')
print('\n'.join(logs.split('\n')[-50:]))

ssh.close()
