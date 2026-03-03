# -*- coding: utf-8 -*-
"""
清理 dl.obplugins.cn 上的旧版本发行包

策略:
  - 保留最近 KEEP_VERSIONS(3) 个版本的完整文件
  - 更老版本: 删除 delta 增量包，保留 full.tar.gz 和安装包
  - 超过 KEEP_FULL(6) 个版本: 整个目录删除

用法:
  python cleanup_old_releases.py          # 实际执行清理
  python cleanup_old_releases.py --dry    # 预览模式，不实际删除
"""
import paramiko
import sys
import re

# 服务器配置
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_RELEASES_DIR = '/data/dl/releases'

# 保留策略
KEEP_VERSIONS = 3    # 最近 3 个版本保留所有文件（含 delta）
KEEP_FULL = 6        # 保留 6 个版本的 full.tar.gz 和安装包


def run_cmd(ssh, cmd):
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode().strip()
    return out


def main():
    dry_run = '--dry' in sys.argv

    print('=' * 60)
    print('Cleanup Old Releases')
    if dry_run:
        print('*** DRY RUN - no files will be deleted ***')
    print('=' * 60)

    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)

    # List version directories
    out = run_cmd(ssh, f'ls -d {REMOTE_RELEASES_DIR}/*/ 2>/dev/null')
    if not out:
        print('No version directories found')
        ssh.close()
        return

    version_dirs = []
    for line in out.split('\n'):
        d = line.strip().rstrip('/')
        if not d:
            continue
        dirname = d.split('/')[-1]
        if re.match(r'^\d+\.\d+\.\d+$', dirname):
            version_dirs.append((dirname, d))

    # Sort by version number
    version_dirs.sort(key=lambda x: tuple(int(p) for p in x[0].split('.')))

    print(f'\nFound {len(version_dirs)} version(s):')
    for i, (ver, path) in enumerate(version_dirs):
        # Get dir size
        size = run_cmd(ssh, f'du -sh {path} 2>/dev/null')
        size_str = size.split('\t')[0] if size else '?'
        marker = ''
        idx = len(version_dirs) - i
        if idx <= KEEP_VERSIONS:
            marker = ' [KEEP ALL]'
        elif idx <= KEEP_FULL:
            marker = ' [KEEP full+installer, CLEAN delta]'
        else:
            marker = ' [DELETE]'
        print(f'  {ver} ({size_str}){marker}')

    if len(version_dirs) <= KEEP_VERSIONS:
        print(f'\nOnly {len(version_dirs)} versions, nothing to clean.')
        ssh.close()
        return

    # Clean delta files from versions beyond KEEP_VERSIONS
    delta_clean_versions = version_dirs[:len(version_dirs) - KEEP_VERSIONS]
    full_delete_versions = version_dirs[:max(0, len(version_dirs) - KEEP_FULL)]

    print(f'\n--- Delta cleanup ({len(delta_clean_versions) - len(full_delete_versions)} version(s)) ---')
    for ver, path in delta_clean_versions:
        if (ver, path) in full_delete_versions:
            continue
        cmd = f'rm -f {path}/delta-from-*.tar.gz {path}/delta-from-*.tar.gz.sig'
        print(f'  {ver}: remove delta-from-*.tar.gz')
        if not dry_run:
            run_cmd(ssh, cmd)

    if full_delete_versions:
        print(f'\n--- Full cleanup ({len(full_delete_versions)} version(s)) ---')
        for ver, path in full_delete_versions:
            print(f'  {ver}: rm -rf {path}')
            if not dry_run:
                run_cmd(ssh, f'rm -rf {path}')

    # Summary
    print('\n--- Disk usage after cleanup ---')
    out = run_cmd(ssh, f'du -sh {REMOTE_RELEASES_DIR}')
    print(f'  {out}')

    ssh.close()
    print('\nDone!')


if __name__ == '__main__':
    main()
