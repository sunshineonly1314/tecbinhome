# -*- coding: utf-8 -*-
"""
部署更新后的 nginx-90-merged.conf 到 90 服务器
包含 /releases/ 静态文件托管配置（用于 ClawdbotCN 热更新）

步骤:
  1. 初始化 /data/dl/releases 目录
  2. 备份现有 Nginx 配置
  3. 上传新配置
  4. nginx -t 测试
  5. 通过则 reload，失败则回滚
"""
import paramiko
import os
import sys

# 服务器配置
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD

# 本地文件
LOCAL_DIR = os.path.dirname(os.path.abspath(__file__))
NGINX_CONF = os.path.join(LOCAL_DIR, 'deploy', 'nginx-90-merged.conf')

# 服务器上的配置路径（与 deploy_security.py 一致）
REMOTE_CONF = '/etc/nginx/conf.d/obplugins.conf'


def run_cmd(ssh, cmd, check=True):
    """执行远程命令"""
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode().strip()
    err = stderr.read().decode().strip()
    exit_code = stdout.channel.recv_exit_status()
    if check and exit_code != 0:
        print(f'  WARNING: exit {exit_code}')
        if err:
            print(f'  stderr: {err}')
        elif out:
            print(f'  stdout: {out}')
    return out, err, exit_code


def main():
    print('=' * 60)
    print('Deploy Nginx Config (with /releases/ for hot-update)')
    print(f'Target: {HOST} ({REMOTE_CONF})')
    print('=' * 60)

    # [1] Check local file
    print('\n[1/5] Checking local files...')
    if not os.path.exists(NGINX_CONF):
        print(f'  ERROR: {NGINX_CONF} not found')
        sys.exit(1)
    print(f'  OK: {NGINX_CONF}')

    # [2] Connect
    print(f'\n[2/5] Connecting to {HOST}...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)
    sftp = ssh.open_sftp()
    print('  Connected')

    # [3] Init releases directory + backup config
    print('\n[3/5] Preparing server...')
    run_cmd(ssh, 'mkdir -p /data/dl/releases')
    # Set ownership to nginx user
    run_cmd(ssh, (
        'id -u nginx >/dev/null 2>&1 && chown -R nginx:nginx /data/dl '
        '|| (id -u www-data >/dev/null 2>&1 && chown -R www-data:www-data /data/dl) '
        '|| true'
    ), check=False)
    print('  /data/dl/releases/ ready')

    # Backup current config
    run_cmd(ssh, f'cp -f {REMOTE_CONF} {REMOTE_CONF}.bak 2>/dev/null', check=False)
    print(f'  Backed up {REMOTE_CONF} -> {REMOTE_CONF}.bak')

    # [4] Upload new config
    print('\n[4/5] Uploading nginx config...')
    sftp.put(NGINX_CONF, REMOTE_CONF)
    print(f'  Uploaded to {REMOTE_CONF}')

    # [5] Test and reload (with rollback on failure)
    print('\n[5/5] Testing and reloading Nginx...')
    out, err, code = run_cmd(ssh, 'nginx -t 2>&1', check=False)
    test_output = out or err
    if code == 0:
        print(f'  nginx -t: OK')
        run_cmd(ssh, 'systemctl reload nginx')
        print('  Nginx reloaded successfully')
    else:
        print(f'  nginx -t FAILED:')
        for line in test_output.split('\n'):
            print(f'    {line}')
        # Rollback
        print('  Rolling back to previous config...')
        run_cmd(ssh, f'cp -f {REMOTE_CONF}.bak {REMOTE_CONF}', check=False)
        out2, _, code2 = run_cmd(ssh, 'nginx -t 2>&1', check=False)
        if code2 == 0:
            run_cmd(ssh, 'systemctl reload nginx')
            print('  Rollback successful, Nginx restored')
        else:
            print(f'  CRITICAL: Rollback also failed! Manual intervention needed.')
        sftp.close()
        ssh.close()
        sys.exit(1)

    # Verify
    print('\n--- Verification ---')
    out, _, _ = run_cmd(ssh, 'ls -la /data/dl/releases/ 2>&1')
    print(f'  /data/dl/releases/:')
    for line in out.split('\n'):
        print(f'    {line}')

    out, _, _ = run_cmd(ssh,
        'curl -sk https://www.obplugins.cn/releases/latest.json 2>&1 | head -5',
        check=False)
    print(f'  GET /releases/latest.json: {out[:200] if out else "(empty or 404 - no file yet)"}')

    sftp.close()
    ssh.close()

    print('\n' + '=' * 60)
    print('Deployment complete!')
    print('=' * 60)
    print('\nUpdate server URL for client:')
    print('  https://www.obplugins.cn/releases/latest.json')
    print('\nNext: use upload_release.py to push first release')


if __name__ == '__main__':
    main()
