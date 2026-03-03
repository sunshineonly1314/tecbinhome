# -*- coding: utf-8 -*-
"""
上传发行版文件到 dl.obplugins.cn 服务器

用法:
  python upload_release.py <version> <release_dir>

示例:
  python upload_release.py 2026.2.28 D:/builds/2026.2.28

release_dir 中应包含客户端 CI 产出的文件:
  - full.tar.gz              全量包
  - delta-from-*.tar.gz      增量包（可选，可多个）
  - checksums.json            校验文件
  - latest.json               更新元数据
  - ClawdbotCN_*_x64-setup.exe  安装包（可选）
  - *.sig                     签名文件（如有）

脚本会:
  1. 在服务器创建 /data/dl/releases/<version>/ 目录
  2. 上传版本目录中的所有文件（带 SHA256 校验）
  3. 清理超过 KEEP_VERSIONS 个旧版本的增量包
  4. 原子更新 latest.json（写临时文件再 mv）
"""
import paramiko
import os
import sys
import json
import hashlib
import re

# 服务器配置
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_RELEASES_DIR = '/data/dl/releases'

# 保留最近 N 个版本的增量包
KEEP_VERSIONS = 3


def run_cmd(ssh, cmd, check=True):
    """执行远程命令"""
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode().strip()
    err = stderr.read().decode().strip()
    exit_code = stdout.channel.recv_exit_status()
    if check and exit_code != 0 and err:
        print(f'  WARNING: {err}')
    return out, err, exit_code


def sha256_file(filepath):
    """计算本地文件 SHA256"""
    h = hashlib.sha256()
    with open(filepath, 'rb') as f:
        for chunk in iter(lambda: f.read(65536), b''):
            h.update(chunk)
    return h.hexdigest()


def upload_with_progress(sftp, local_path, remote_path):
    """带进度显示的文件上传"""
    file_size = os.path.getsize(local_path)
    filename = os.path.basename(local_path)
    size_mb = file_size / (1024 * 1024)

    def progress(transferred, total):
        pct = transferred / total * 100
        print(f'\r  {filename} ({size_mb:.1f}MB): {pct:.0f}%', end='', flush=True)

    sftp.put(local_path, remote_path, callback=progress)
    print()  # newline after progress


def verify_remote_file(ssh, remote_path, expected_sha256):
    """校验远端文件 SHA256"""
    out, _, code = run_cmd(ssh, f'sha256sum {remote_path}', check=False)
    if code != 0:
        return False, 'sha256sum command failed'
    remote_hash = out.split()[0] if out else ''
    if remote_hash == expected_sha256:
        return True, remote_hash
    return False, f'expected {expected_sha256[:16]}... got {remote_hash[:16]}...'


def parse_version_tuple(version_str):
    """'2026.2.28' -> (2026, 2, 28)"""
    return tuple(int(p) for p in version_str.split('.'))


def main():
    if len(sys.argv) < 3:
        print('Usage: python upload_release.py <version> <release_dir>')
        print('Example: python upload_release.py 2026.2.28 D:/builds/2026.2.28')
        sys.exit(1)

    version = sys.argv[1]
    release_dir = sys.argv[2]

    if not re.match(r'^\d+\.\d+\.\d+$', version):
        print(f'ERROR: Invalid version format: {version}')
        print('Expected format: YYYY.M.D (e.g. 2026.2.28)')
        sys.exit(1)

    if not os.path.isdir(release_dir):
        print(f'ERROR: Release directory not found: {release_dir}')
        sys.exit(1)

    print('=' * 60)
    print(f'Upload Release v{version}')
    print(f'From: {release_dir}')
    print(f'To:   {HOST}:{REMOTE_RELEASES_DIR}/{version}/')
    print('=' * 60)

    # [1] Scan and categorize local files
    print('\n[1/5] Scanning release directory...')
    files = os.listdir(release_dir)
    latest_json_path = None
    latest_sig_path = None
    version_files = []  # (filename, filepath, sha256)

    for f in sorted(files):
        filepath = os.path.join(release_dir, f)
        if not os.path.isfile(filepath):
            continue
        size_mb = os.path.getsize(filepath) / (1024 * 1024)

        if f == 'latest.json':
            latest_json_path = filepath
            print(f'  [ROOT] latest.json ({size_mb:.2f}MB)')
        elif f == 'latest.json.sig':
            latest_sig_path = filepath
            print(f'  [ROOT] latest.json.sig')
        else:
            file_hash = sha256_file(filepath)
            version_files.append((f, filepath, file_hash))
            print(f'  [VER]  {f} ({size_mb:.2f}MB) sha256:{file_hash[:16]}...')

    if not latest_json_path:
        print('  WARNING: latest.json not found in release_dir')
        print('  The /releases/latest.json on server will NOT be updated.')

    if not version_files:
        print('  ERROR: No version files to upload')
        sys.exit(1)

    # Validate latest.json content
    if latest_json_path:
        with open(latest_json_path, 'r', encoding='utf-8') as f:
            latest_data = json.load(f)
        if latest_data.get('version') != version:
            print(f'  ERROR: latest.json version "{latest_data.get("version")}" != "{version}"')
            sys.exit(1)

    # [2] Connect
    print(f'\n[2/5] Connecting to {HOST}...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)
    sftp = ssh.open_sftp()
    print('  Connected')

    # [3] Upload version-specific files (with integrity check)
    print(f'\n[3/5] Uploading version files to {version}/...')
    run_cmd(ssh, f'mkdir -p {REMOTE_RELEASES_DIR}/{version}')

    upload_errors = []
    for filename, filepath, local_hash in version_files:
        remote_path = f'{REMOTE_RELEASES_DIR}/{version}/{filename}'
        upload_with_progress(sftp, filepath, remote_path)

        # Verify integrity
        ok, msg = verify_remote_file(ssh, remote_path, local_hash)
        if ok:
            print(f'    verified OK')
        else:
            print(f'    VERIFY FAILED: {msg}')
            upload_errors.append(filename)

    if upload_errors:
        print(f'\n  ERROR: {len(upload_errors)} file(s) failed verification: {upload_errors}')
        print('  Aborting — latest.json will NOT be updated.')
        sftp.close()
        ssh.close()
        sys.exit(1)

    # [4] Clean old delta packages BEFORE updating latest.json
    # This ensures clients never see a latest.json pointing to deleted delta files.
    print(f'\n[4/5] Cleaning old versions (keep last {KEEP_VERSIONS})...')
    out, _, _ = run_cmd(ssh, f'ls -d {REMOTE_RELEASES_DIR}/*/ 2>/dev/null', check=False)
    if out:
        version_dirs = []
        for d in out.split('\n'):
            d = d.strip().rstrip('/')
            if not d:
                continue
            dirname = d.split('/')[-1]
            if re.match(r'^\d+\.\d+\.\d+$', dirname):
                version_dirs.append((dirname, d))

        # Sort in Python (avoids sort -V portability issues)
        version_dirs.sort(key=lambda x: parse_version_tuple(x[0]))

        if len(version_dirs) > KEEP_VERSIONS:
            to_clean = version_dirs[:len(version_dirs) - KEEP_VERSIONS]
            for dir_name, dir_path in to_clean:
                print(f'  Cleaning delta files in {dir_name}...')
                run_cmd(ssh, f'rm -f {dir_path}/delta-from-*.tar.gz {dir_path}/delta-from-*.tar.gz.sig', check=False)
            print(f'  Cleaned {len(to_clean)} old version(s)')
        else:
            print(f'  Only {len(version_dirs)} version(s) on server, nothing to clean')
    else:
        print('  No existing versions found')

    # [5] Atomic update of latest.json (write to tmp, then mv)
    # mv on same filesystem is atomic — clients never see a partial file.
    if latest_json_path:
        print('\n[5/5] Updating latest.json (atomic)...')
        tmp_path = f'{REMOTE_RELEASES_DIR}/latest.json.tmp'
        final_path = f'{REMOTE_RELEASES_DIR}/latest.json'

        # Backup current latest.json
        run_cmd(ssh, f'cp -f {final_path} {final_path}.bak 2>/dev/null', check=False)

        sftp.put(latest_json_path, tmp_path)
        run_cmd(ssh, f'mv -f {tmp_path} {final_path}')
        print(f'  latest.json updated')

        if latest_sig_path:
            tmp_sig = f'{REMOTE_RELEASES_DIR}/latest.json.sig.tmp'
            sftp.put(latest_sig_path, tmp_sig)
            run_cmd(ssh, f'mv -f {tmp_sig} {REMOTE_RELEASES_DIR}/latest.json.sig')
            print(f'  latest.json.sig updated')
    else:
        print('\n[5/5] Skipped — no latest.json to upload')

    sftp.close()
    ssh.close()

    print('\n' + '=' * 60)
    print(f'Release v{version} uploaded successfully!')
    print('=' * 60)
    print(f'\nVerify: curl -s https://dl.obplugins.cn/releases/latest.json | python -m json.tool')
    print(f'Full:   https://dl.obplugins.cn/releases/{version}/full.tar.gz')


if __name__ == '__main__':
    main()
