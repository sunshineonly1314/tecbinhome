import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=10)

# 尝试用 systemd 重启
print('Trying systemctl restart...')
stdin, stdout, stderr = ssh.exec_command('systemctl restart tecbinai || systemctl restart tecbinai-backend || echo "No systemd service found"', timeout=30)
out = stdout.read().decode('utf-8')
err = stderr.read().decode('utf-8')
print(out)
print(err)

# 如果没有 systemd 服务，手动杀进程
print('\nKilling process by PID...')
stdin, stdout, stderr = ssh.exec_command('kill -9 2079952', timeout=10)
print(stdout.read().decode('utf-8'))
print(stderr.read().decode('utf-8'))

import time
time.sleep(2)

# 检查是否还有进程
stdin, stdout, stderr = ssh.exec_command('pgrep -f tecbinai-backend', timeout=10)
pid = stdout.read().decode('utf-8').strip()
print(f'Remaining process: {pid if pid else "None"}')

# 如果没有进程了，启动新的
if not pid:
    print('Starting new process...')
    stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && nohup java -jar -Dspring.profiles.active=prod tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &', timeout=10)
    time.sleep(15)
    stdin, stdout, stderr = ssh.exec_command('pgrep -f tecbinai-backend', timeout=10)
    new_pid = stdout.read().decode('utf-8').strip()
    print(f'New process PID: {new_pid}')

ssh.close()
