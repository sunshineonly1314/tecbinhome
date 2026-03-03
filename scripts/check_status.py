import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=10)

# 检查进程
stdin, stdout, stderr = ssh.exec_command('ps aux | grep java | grep -v grep', timeout=10)
print('Java processes:')
print(stdout.read().decode('utf-8') or '  (none)')

# 检查日志最后几行
stdin, stdout, stderr = ssh.exec_command('tail -20 /root/tecbinai/logs/app.log', timeout=10)
print('\nRecent logs:')
print(stdout.read().decode('utf-8'))

ssh.close()
