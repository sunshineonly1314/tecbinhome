#!/usr/bin/env python
# -*- coding: utf-8 -*-
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

ssh = paramiko.SSHClient()
ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
ssh.connect(SERVER_HOST, 22, 'root', SERVER_PASSWORD, timeout=30)

# Check recent logs with client_feedback keyword
print('=== Searching for client_feedback or ClientFeedback errors ===')
stdin, stdout, stderr = ssh.exec_command('grep -i "client.*feedback\\|clientfeedback\\|v1/feedback" /root/tecbinai/logs/app.log | tail -50')
logs = stdout.read().decode()
print(logs if logs else 'No matches found')

print('\n=== Last 200 lines with ERROR ===')
stdin, stdout, stderr = ssh.exec_command('grep -i "error\\|exception" /root/tecbinai/logs/app.log | tail -30')
logs = stdout.read().decode()
print(logs[-3000:] if logs else 'No errors found')

ssh.close()
