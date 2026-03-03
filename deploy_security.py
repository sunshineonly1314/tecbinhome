# -*- coding: utf-8 -*-
"""
90 Server Security Deployment Script
Deploys: Nginx security config + Backend JAR + Frontend keygen page
Target: 121.43.61.90 (obplugins.cn)
"""
import paramiko
import os
import time
import sys

# Server config
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_DIR = '/root/tecbinai'

# Local paths
LOCAL_DIR = r'd:\codeknowledge\tecbinaihome'
BACKEND_JAR = os.path.join(LOCAL_DIR, 'backend', 'target', 'tecbinai-backend-1.0.0.jar')
FRONTEND_DIST = os.path.join(LOCAL_DIR, 'frontend', 'dist')
NGINX_CONF = os.path.join(LOCAL_DIR, 'deploy', 'nginx-90-merged.conf')
NGINX_RATE_LIMIT = os.path.join(LOCAL_DIR, 'deploy', 'nginx-rate-limit-zones.conf')

def run_cmd(ssh, cmd, desc=""):
    """Run remote command and return output"""
    if desc:
        print(f'    {desc}')
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode('utf-8', errors='replace')
    err = stderr.read().decode('utf-8', errors='replace')
    return out, err

def upload_file(sftp, local_path, remote_path):
    """Upload single file"""
    print(f'    Uploading: {os.path.basename(local_path)} -> {remote_path}')
    sftp.put(local_path, remote_path)

def upload_directory(sftp, local_dir, remote_dir, ssh):
    """Upload entire directory recursively"""
    try:
        sftp.stat(remote_dir)
    except FileNotFoundError:
        ssh.exec_command(f'mkdir -p {remote_dir}')
        time.sleep(0.5)

    for item in os.listdir(local_dir):
        local_path = os.path.join(local_dir, item)
        remote_path = f'{remote_dir}/{item}'

        if os.path.isfile(local_path):
            upload_file(sftp, local_path, remote_path)
        elif os.path.isdir(local_path):
            upload_directory(sftp, local_path, remote_path, ssh)

def main():
    print('=' * 60)
    print('  90 Server Security Deployment')
    print('  Target: 121.43.61.90 (obplugins.cn)')
    print('=' * 60)

    # [1/7] Check local files
    print('\n[1/7] Checking local files...')
    missing = []
    for f, desc in [(BACKEND_JAR, 'Backend JAR'), (NGINX_CONF, 'Nginx config'),
                     (NGINX_RATE_LIMIT, 'Rate limit zones')]:
        if os.path.exists(f):
            print(f'  OK: {desc}')
        else:
            print(f'  MISSING: {desc} ({f})')
            missing.append(desc)
    if not os.path.exists(FRONTEND_DIST):
        print(f'  MISSING: Frontend dist')
        missing.append('Frontend dist')
    else:
        print(f'  OK: Frontend dist')

    if missing:
        print(f'\nERROR: Missing files: {", ".join(missing)}')
        return 1

    # [2/7] Connect
    print('\n[2/7] Connecting to server...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD, timeout=15)
    sftp = ssh.open_sftp()
    print(f'  Connected to {HOST}')

    # [3/7] Backup current nginx config
    print('\n[3/7] Backing up current nginx config...')
    timestamp = time.strftime('%Y%m%d_%H%M%S')
    run_cmd(ssh, f'cp /etc/nginx/nginx.conf /etc/nginx/nginx.conf.bak.{timestamp}',
            'Backed up nginx.conf')
    # Find and backup the current site config
    out, _ = run_cmd(ssh, 'ls /etc/nginx/conf.d/ 2>/dev/null || ls /etc/nginx/sites-enabled/ 2>/dev/null || echo "no-conf-dir"')
    print(f'    Current nginx configs: {out.strip()[:100]}')

    # Check if there's an existing obplugins config
    run_cmd(ssh, f'cp /etc/nginx/conf.d/obplugins*.conf /etc/nginx/conf.d/obplugins.conf.bak.{timestamp} 2>/dev/null || true')

    # [4/7] Deploy nginx configs
    print('\n[4/7] Deploying nginx configs...')

    # Upload the rate limit zones config for reference
    upload_file(sftp, NGINX_RATE_LIMIT, '/root/tecbinai/nginx-rate-limit-zones.conf')

    # Upload the server config
    upload_file(sftp, NGINX_CONF, '/etc/nginx/conf.d/obplugins.conf')

    # Inject rate limit zones into nginx.conf http{} block
    print('    Injecting rate limit zones into nginx.conf...')

    # Check if rate limit zones already exist
    out, _ = run_cmd(ssh, 'grep -c "zone=api_general" /etc/nginx/nginx.conf 2>/dev/null || echo "0"')
    if out.strip() == '0':
        # Need to inject rate limit zones
        # Read the rate limit zones content
        with open(NGINX_RATE_LIMIT, 'r') as f:
            rate_limit_content = f.read()

        # Extract just the directives (skip comments)
        directives = []
        for line in rate_limit_content.split('\n'):
            line = line.strip()
            if line.startswith('limit_') :
                directives.append(f'    {line}')

        inject_block = '\n'.join(directives)

        # Use sed to inject after the first line containing 'http {' or 'http{'
        # Write the directives to a temp file and inject
        temp_content = '\n'.join(directives)
        run_cmd(ssh, f'''cat > /tmp/rate_limit_inject.txt << 'RATELIMIT'
    # === Security Rate Limiting Zones (added {timestamp}) ===
{inject_block}
    # === End Rate Limiting Zones ===
RATELIMIT''')

        run_cmd(ssh, r"sed -i '/^http\s*{/r /tmp/rate_limit_inject.txt' /etc/nginx/nginx.conf",
                'Injected rate limit zones into http{} block')
        run_cmd(ssh, 'rm -f /tmp/rate_limit_inject.txt')
    else:
        print('    Rate limit zones already present in nginx.conf, skipping injection')

    # Test nginx config
    print('    Testing nginx config...')
    out, err = run_cmd(ssh, 'nginx -t 2>&1')
    full_output = out + err
    if 'successful' in full_output:
        print('    nginx -t: OK')
        # Reload nginx
        run_cmd(ssh, 'nginx -s reload', 'Nginx reloaded')
    else:
        print(f'    nginx -t FAILED: {full_output}')
        print('    Restoring backup...')
        run_cmd(ssh, f'cp /etc/nginx/nginx.conf.bak.{timestamp} /etc/nginx/nginx.conf')
        run_cmd(ssh, f'cp /etc/nginx/conf.d/obplugins.conf.bak.{timestamp} /etc/nginx/conf.d/obplugins.conf 2>/dev/null || true')
        print('    Restored. Aborting nginx deployment.')
        # Continue with backend deployment anyway

    # [5/7] Upload backend JAR
    print('\n[5/7] Uploading backend JAR...')
    remote_jar = f'{REMOTE_DIR}/tecbinai-backend-1.0.0.jar'
    upload_file(sftp, BACKEND_JAR, remote_jar)
    print('    Backend JAR uploaded')

    # [6/7] Upload frontend files
    print('\n[6/7] Uploading frontend files...')
    remote_frontend = f'{REMOTE_DIR}/frontend'
    run_cmd(ssh, f'mkdir -p {remote_frontend}')
    upload_directory(sftp, FRONTEND_DIST, remote_frontend, ssh)
    print('    Frontend files uploaded')

    # [7/7] Restart Java service
    print('\n[7/7] Restarting Java service...')

    # Stop old service
    run_cmd(ssh, 'pkill -9 -f "tecbinai-backend" 2>&1 || true', 'Stopping old service...')
    time.sleep(3)

    # Ensure log directory exists
    run_cmd(ssh, f'mkdir -p {REMOTE_DIR}/logs')

    # Start new service
    run_cmd(ssh, f'cd {REMOTE_DIR} && nohup java -jar -Dspring.profiles.active=prod tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &',
            'Starting new service...')
    time.sleep(8)

    # Check service status
    out, _ = run_cmd(ssh, 'ps aux | grep tecbinai-backend | grep -v grep | head -1')
    if 'java' in out:
        print('    Service started successfully!')
    else:
        print('    WARNING: Service may not have started!')

    # Check startup logs
    print('\n  Startup logs:')
    out, _ = run_cmd(ssh, f'tail -10 {REMOTE_DIR}/logs/app.log 2>&1')
    if out:
        for line in out.strip().split('\n')[-5:]:
            print(f'    {line[:120]}')

    # Quick health check
    print('\n  Health check:')
    time.sleep(2)
    out, _ = run_cmd(ssh, 'curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:8081/api/actuator/health 2>/dev/null || echo "failed"')
    print(f'    Actuator health: HTTP {out.strip()}')

    out, _ = run_cmd(ssh, 'curl -s -o /dev/null -w "%{http_code}" https://www.obplugins.cn/ 2>/dev/null || echo "failed"')
    print(f'    Frontend (HTTPS): HTTP {out.strip()}')

    sftp.close()
    ssh.close()

    print('\n' + '=' * 60)
    print('  Deployment Complete!')
    print('=' * 60)
    print(f'\n  Frontend: https://www.obplugins.cn')
    print(f'  Backend:  https://www.obplugins.cn/api')
    return 0

if __name__ == '__main__':
    sys.exit(main())
