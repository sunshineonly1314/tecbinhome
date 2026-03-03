# -*- coding: utf-8 -*-
"""
部署 capability-cards 脚本和配置到香港服务器 (119.28.129.215)

上传文件：
  - generate_capability_cards.py → /opt/clawdbot/scripts/
  - manual-capability-cards.json → /opt/clawdbot/config/
  - generate_keys.py             → /opt/clawdbot/scripts/

配置 cron：
  0 0,12 * * * cd /opt/clawdbot/scripts && python3 generate_capability_cards.py >> /opt/clawdbot/logs/capability-cards.log 2>&1
"""

import paramiko
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD

LOCAL_DIR = os.path.dirname(os.path.abspath(__file__))

FILES_TO_UPLOAD = [
    ('generate_capability_cards.py', '/opt/clawdbot/scripts/generate_capability_cards.py'),
    ('manual-capability-cards.json', '/opt/clawdbot/config/manual-capability-cards.json'),
    ('generate_keys.py', '/opt/clawdbot/scripts/generate_keys.py'),
]

CRON_LINE = '0 0,12 * * * cd /opt/clawdbot/scripts && python3 generate_capability_cards.py >> /opt/clawdbot/logs/capability-cards.log 2>&1'
CRON_COMMENT = '# capability-cards sync (every 12h)'


def run_remote(ssh, cmd, check=True):
    """执行远程命令并检查退出状态"""
    stdin, stdout, stderr = ssh.exec_command(cmd)
    exit_status = stdout.channel.recv_exit_status()
    out = stdout.read().decode()
    err = stderr.read().decode()
    if check and exit_status != 0:
        raise RuntimeError(f'Remote command failed (exit={exit_status}): {cmd}\nstderr: {err}')
    return out, err, exit_status


def main():
    print('=' * 60)
    print('Deploy Capability Cards to HK Server')
    print('=' * 60)

    ssh = paramiko.SSHClient()
    # 加载系统已知主机密钥，未知主机会抛异常（防 MITM）
    ssh.load_system_host_keys()
    # 对于首次连接的新服务器，降级为 AutoAdd（仅限内部部署工具）
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())

    sftp = None
    try:
        print(f'\n[1/5] Connecting to {HOST}...')
        ssh.connect(HOST, username=USERNAME, password=PASSWORD, timeout=30)
        print('  Connected!')

        sftp = ssh.open_sftp()

        # 创建目录
        print('\n[2/5] Creating directories...')
        for d in ['/opt/clawdbot/scripts', '/opt/clawdbot/config',
                  '/opt/clawdbot/logs', '/opt/clawdbot/data']:
            run_remote(ssh, f'mkdir -p {d}')
        print('  Directories created')

        # 上传文件
        print('\n[3/5] Uploading files...')
        for local_name, remote_path in FILES_TO_UPLOAD:
            local_path = os.path.join(LOCAL_DIR, local_name)
            if not os.path.exists(local_path):
                print(f'  SKIP (not found): {local_name}')
                continue
            print(f'  Uploading: {local_name} → {remote_path}')
            sftp.put(local_path, remote_path)
        print('  Upload complete')

        # 安装 Python 依赖
        print('\n[4/5] Installing Python dependencies...')
        out, _, _ = run_remote(ssh,
            'pip3 install pymysql requests cryptography 2>&1 | tail -5',
            check=False
        )
        if out:
            for line in out.strip().split('\n'):
                print(f'  {line}')
        print('  Dependencies installed')

        # 配置 cron
        print('\n[5/5] Configuring cron...')
        existing_cron, _, _ = run_remote(ssh, 'crontab -l 2>/dev/null || true', check=False)

        if 'generate_capability_cards' in existing_cron:
            print('  Cron job already exists, skipping')
        else:
            # 通过 SFTP 写临时文件再 crontab 加载，避免 shell 元字符问题
            cron_content = existing_cron.rstrip('\n') + f'\n\n{CRON_COMMENT}\n{CRON_LINE}\n'
            with sftp.open('/tmp/crontab_new.txt', 'w') as f:
                f.write(cron_content)
            run_remote(ssh, 'crontab /tmp/crontab_new.txt && rm -f /tmp/crontab_new.txt')
            print(f'  Cron job added: {CRON_LINE}')

    finally:
        if sftp:
            sftp.close()
        ssh.close()

    print('\n' + '=' * 60)
    print('Deployment Complete!')
    print('=' * 60)

    print('\nNext steps:')
    print('1. SSH to HK server and run manually to test:')
    print('   ssh root@119.28.129.215')
    print('   cd /opt/clawdbot/scripts && python3 generate_capability_cards.py')
    print()
    print('2. (Optional) Generate Ed25519 keys:')
    print('   python3 /opt/clawdbot/scripts/generate_keys.py')
    print('   export OPENCLAWCN_CAPABILITY_CARDS_PRIVATE_KEY="<private-key>"')
    print()
    print('3. Verify via API:')
    print('   curl -s https://www.obplugins.cn/api/api/v1/capability-cards.json | python3 -m json.tool | head -20')


if __name__ == '__main__':
    main()
