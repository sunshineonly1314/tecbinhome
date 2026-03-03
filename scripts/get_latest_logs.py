import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

# 连接服务器
ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=30)

print('Connected to server')

# 查看最新日志
stdin, stdout, stderr = ssh.exec_command('tail -200 /root/tecbinai/logs/app.log | grep -A 50 "ERROR\\|Exception"')
output = stdout.read().decode('utf-8')

if output:
    print('Errors found:')
    print(output[-3000:])  # 最后3000字符
else:
    # 如果没有错误，显示最新日志
    stdin, stdout, stderr = ssh.exec_command('tail -50 /root/tecbinai/logs/app.log')
    output = stdout.read().decode('utf-8')
    print('Latest logs:')
    print(output)

ssh.close()
