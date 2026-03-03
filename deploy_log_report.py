# -*- coding: utf-8 -*-
"""
日志上报工单系统部署脚本
- 执行 V14 建表 SQL
- 创建日志存储目录 /data/log-reports/
- 上传 JAR 包
- 重启服务
目标服务器：90 (121.43.61.90)
"""
import paramiko
import os
import time

# 服务器配置
from server_config import SERVER_HOST, SERVER_PASSWORD
HOST = SERVER_HOST
USERNAME = 'root'
PASSWORD = SERVER_PASSWORD
REMOTE_DIR = '/root/tecbinai'

# 本地路径
LOCAL_DIR = r'd:\codeknowledge\tecbinaihome'
BACKEND_JAR = os.path.join(LOCAL_DIR, 'backend', 'target', 'tecbinai-backend-1.0.0.jar')
SQL_FILE = os.path.join(LOCAL_DIR, 'backend', 'src', 'main', 'resources', 'db', 'V14__add_log_reports_table.sql')


def run_command(ssh, cmd, desc=""):
    """执行远程命令并打印结果"""
    if desc:
        print(f'  {desc}')
    stdin, stdout, stderr = ssh.exec_command(cmd)
    out = stdout.read().decode().strip()
    err = stderr.read().decode().strip()
    if out:
        for line in out.split('\n'):
            print(f'    {line}')
    if err and 'Warning' not in err:
        for line in err.split('\n'):
            print(f'    [stderr] {line}')
    return out, err


def main():
    print('=' * 60)
    print('日志上报工单系统部署 -> 90 服务器 (121.43.61.90)')
    print('=' * 60)

    # [1] 检查本地文件
    print('\n[1/5] 检查本地文件...')
    if not os.path.exists(BACKEND_JAR):
        print(f'  ERROR: JAR 不存在: {BACKEND_JAR}')
        print('  请先执行: cd backend && mvn package -DskipTests')
        return
    jar_size = os.path.getsize(BACKEND_JAR) / 1024 / 1024
    print(f'  JAR: OK ({jar_size:.1f} MB)')

    if not os.path.exists(SQL_FILE):
        print(f'  ERROR: SQL 不存在: {SQL_FILE}')
        return
    print(f'  SQL: OK')

    # [2] 连接服务器
    print('\n[2/5] 连接服务器...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(HOST, username=USERNAME, password=PASSWORD)
    sftp = ssh.open_sftp()
    print(f'  已连接 {HOST}')

    # [3] 执行数据库迁移
    print('\n[3/5] 执行数据库迁移...')

    # 上传 SQL 文件
    remote_sql = f'{REMOTE_DIR}/V14__add_log_reports_table.sql'
    sftp.put(SQL_FILE, remote_sql)
    print('  SQL 文件已上传')

    # 执行 SQL
    run_command(ssh,
        f'mysql -u root -p"sunbingood@123" -h 106.15.198.253 -P 3310 tecbinai < {remote_sql} 2>&1',
        '执行建表 SQL...')

    # 验证表是否创建成功
    out, _ = run_command(ssh,
        'mysql -u root -p"sunbingood@123" -h 106.15.198.253 -P 3310 tecbinai -e "SHOW TABLES LIKE \'log_reports\'" 2>&1',
        '验证表是否创建...')
    if 'log_reports' in out:
        print('    [OK] log_reports 表创建成功')
    else:
        print('    [FAIL] 表创建可能失败，请检查')

    # 清理远程 SQL 文件
    run_command(ssh, f'rm -f {remote_sql}')

    # [4] 创建存储目录 + 上传 JAR
    print('\n[4/5] 准备部署文件...')

    # 创建日志存储目录
    run_command(ssh, 'mkdir -p /data/log-reports', '创建日志存储目录 /data/log-reports/')
    run_command(ssh, 'chmod 755 /data/log-reports')
    print('    [OK] /data/log-reports/ 已就绪')

    # 创建日志输出目录
    run_command(ssh, f'mkdir -p {REMOTE_DIR}/logs')

    # 上传 JAR
    print('  上传 JAR 包...')
    remote_jar = f'{REMOTE_DIR}/tecbinai-backend-1.0.0.jar'
    sftp.put(BACKEND_JAR, remote_jar)
    print(f'    [OK] JAR 已上传 ({jar_size:.1f} MB)')

    # [5] 重启服务
    print('\n[5/5] 重启服务...')

    # 停止旧服务
    run_command(ssh, 'pkill -9 -f "tecbinai-backend" 2>&1 || true', '停止旧进程...')
    time.sleep(2)

    # 启动新服务
    run_command(ssh,
        f'cd {REMOTE_DIR} && nohup java -jar -Dspring.profiles.active=prod tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &',
        '启动新服务...')
    time.sleep(8)

    # 检查进程状态
    out, _ = run_command(ssh, 'ps aux | grep tecbinai-backend | grep -v grep | head -1')
    if 'java' in out:
        print('    [OK] 服务已启动')
    else:
        print('    [FAIL] 服务可能未启动，请检查日志')

    # 检查启动日志
    print('\n  最近日志:')
    run_command(ssh, f'tail -5 {REMOTE_DIR}/logs/app.log 2>&1')

    # [6] 验证接口
    print('\n[验证] 测试健康检查接口...')
    time.sleep(3)
    out, _ = run_command(ssh,
        'curl -s http://127.0.0.1:8081/api/api/v1/log-report/health 2>&1')
    if '"ok"' in out or '"status"' in out:
        print('    [OK] /health 接口正常')
    else:
        print('    [FAIL] /health 接口可能异常，请手动检查')

    sftp.close()
    ssh.close()

    print('\n' + '=' * 60)
    print('部署完成!')
    print('=' * 60)
    print(f'\n日志上报接口: https://www.obplugins.cn/api/api/v1/log-report/')
    print(f'健康检查:     https://www.obplugins.cn/api/api/v1/log-report/health')
    print(f'管理端列表:   https://www.obplugins.cn/api/api/v1/log-report/admin/list')
    print(f'\n日志存储目录: /data/log-reports/')
    print(f'Admin Token:  test-token-for-dev-20260222 (默认)')


if __name__ == '__main__':
    main()
