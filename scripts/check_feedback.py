#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""查询反馈数据"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

try:
    import paramiko
except ImportError:
    import subprocess
    subprocess.run([sys.executable, '-m', 'pip', 'install', 'paramiko', '-q'])
    import paramiko

SERVER_USER = 'root'
SERVER_PASS = SERVER_PASSWORD

def main():
    print('Connecting to server...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(SERVER_HOST, 22, SERVER_USER, SERVER_PASS, timeout=30)
    print('Connected!\n')

    # Check MySQL status first
    print('=== MySQL Status ===')
    stdin, stdout, stderr = ssh.exec_command('systemctl status mysql 2>/dev/null || systemctl status mysqld 2>/dev/null || service mysql status 2>/dev/null')
    print(stdout.read().decode('utf-8')[:500])
    
    # Check if MySQL is running
    stdin, stdout, stderr = ssh.exec_command('docker ps 2>/dev/null | grep -i mysql')
    docker_out = stdout.read().decode('utf-8')
    if docker_out:
        print('MySQL running in Docker:')
        print(docker_out)
    
    # Query feedback table
    print('\n=== feedback table (website) ===')
    cmd1 = "mysql -h 127.0.0.1 -u root -p'sunbingood@123' tecbinai -N -e 'SELECT COUNT(*) FROM feedback'"
    stdin, stdout, stderr = ssh.exec_command(cmd1)
    count1 = stdout.read().decode('utf-8').strip()
    err1 = stderr.read().decode('utf-8')
    print(f'Total count: {count1}')
    if 'error' in err1.lower():
        print(f'Error: {err1}')
    
    if count1 and int(count1) > 0:
        cmd2 = "mysql -h 127.0.0.1 -u root -p'sunbingood@123' tecbinai -e 'SELECT * FROM feedback ORDER BY created_at DESC LIMIT 10'"
        stdin, stdout, stderr = ssh.exec_command(cmd2)
        print(stdout.read().decode('utf-8'))
    else:
        print('No data in feedback table')
    
    # Query client_feedback table
    print('\n=== client_feedback table (ClawdBot client) ===')
    cmd3 = "mysql -h 127.0.0.1 -u root -p'sunbingood@123' tecbinai -N -e 'SELECT COUNT(*) FROM client_feedback'"
    stdin, stdout, stderr = ssh.exec_command(cmd3)
    count2 = stdout.read().decode('utf-8').strip()
    err3 = stderr.read().decode('utf-8')
    print(f'Total count: {count2}')
    if 'error' in err3.lower():
        print(f'Error: {err3}')
    
    if count2 and int(count2) > 0:
        import base64
        
        # Get raw bytes with base64
        cmd4 = """docker exec tecbinai-mysql mysql -u root -p'sunbingood@123' tecbinai --default-character-set=utf8mb4 -N -e "SELECT CONCAT('ID:', id, ' | Type:', type, ' | Contact:', IFNULL(contact,'N/A'), ' | Time:', created_at, ' | Content:', content) FROM client_feedback ORDER BY created_at DESC" 2>/dev/null | base64"""
        stdin, stdout, stderr = ssh.exec_command(cmd4)
        b64_out = stdout.read().decode('ascii').strip()
        
        if b64_out:
            raw_bytes = base64.b64decode(b64_out)
            # Write to file with UTF-8 encoding
            output_file = 'd:/codeknowledge/tecbinaihome/scripts/feedback_result.txt'
            with open(output_file, 'wb') as f:
                f.write(raw_bytes)
            print(f'Results saved to: {output_file}')
            
            # Also print for terminal (may have encoding issues)
            try:
                print(raw_bytes.decode('utf-8'))
            except:
                print('(Terminal display has encoding issues, please check the file)')
    else:
        print('No data in client_feedback table')
    
    ssh.close()

if __name__ == '__main__':
    main()
