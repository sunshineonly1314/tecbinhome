import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

# 连接服务器
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD)

# 查看最新日志
stdin, stdout, stderr = ssh.exec_command('tail -100 /root/tecbinai/logs/app.log')
output = stdout.read().decode('utf-8')
error = stderr.read().decode('utf-8')

with open('server_logs.txt', 'w', encoding='utf-8') as f:
    f.write(output)
    if error:
        f.write('\n\nSTDERR:\n')
        f.write(error)

print('Logs saved to server_logs.txt')
print('Last 30 lines:')
print('\n'.join(output.split('\n')[-30:]))

ssh.close()
