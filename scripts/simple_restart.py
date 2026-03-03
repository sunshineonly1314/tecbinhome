import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=10)

# 一次性执行所有命令
cmd = '''
pkill -9 -f tecbinai-backend
sleep 2
cd /root/tecbinai
> logs/app.log
nohup java -jar tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &
sleep 15
pgrep -f tecbinai-backend
tail -30 logs/app.log
'''

stdin, stdout, stderr = ssh.exec_command(cmd, timeout=60)
print(stdout.read().decode('utf-8'))
print(stderr.read().decode('utf-8'))
ssh.close()
