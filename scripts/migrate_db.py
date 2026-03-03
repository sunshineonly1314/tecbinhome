#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
执行数据库迁移: 创建 client_feedback 表
"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko

SERVER = SERVER_HOST
USER = 'root'
PASSWD = SERVER_PASSWORD
DB_NAME = 'tecbinai'

SQL = """
CREATE TABLE IF NOT EXISTS client_feedback (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    client_id VARCHAR(64) NOT NULL,
    device_id VARCHAR(128) NOT NULL,
    type ENUM('suggestion', 'bug') NOT NULL DEFAULT 'suggestion',
    content TEXT NOT NULL,
    contact VARCHAR(200),
    attachments MEDIUMTEXT,
    app_version VARCHAR(20),
    platform VARCHAR(50),
    page VARCHAR(50),
    user_agent VARCHAR(512),
    ip_address VARCHAR(64),
    status ENUM('pending', 'processed', 'ignored') DEFAULT 'pending',
    admin_note TEXT,
    client_created_at TIMESTAMP NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_client_id (client_id),
    INDEX idx_device_id (device_id),
    INDEX idx_type (type),
    INDEX idx_status (status),
    INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
"""

def main():
    print('Connecting to server...')
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(SERVER, 22, USER, PASSWD, timeout=30)
    
    # Upload SQL to remote temp file
    print('Uploading migration script...')
    sftp = ssh.open_sftp()
    with sftp.open('/tmp/migrate_v8.sql', 'w') as f:
        f.write(SQL)
    sftp.close()
    
    # Execute migration (use TCP connection for Docker MySQL)
    print('Executing database migration...')
    cmd = f"mysql -h 127.0.0.1 -u root -p'{PASSWD}' {DB_NAME} < /tmp/migrate_v8.sql"
    stdin, stdout, stderr = ssh.exec_command(cmd)
    exit_code = stdout.channel.recv_exit_status()
    err = stderr.read().decode()
    
    if exit_code == 0:
        print('[OK] Database migration completed!')
    else:
        print(f'[FAIL] Migration failed: {err}')
        ssh.close()
        return False
    
    # Verify table creation
    print('Verifying table creation...')
    cmd = f"mysql -h 127.0.0.1 -u root -p'{PASSWD}' {DB_NAME} -e 'SHOW TABLES LIKE \"client_feedback\";'"
    stdin, stdout, stderr = ssh.exec_command(cmd)
    result = stdout.read().decode()
    
    if 'client_feedback' in result:
        print('[OK] Table client_feedback created successfully')
    else:
        print('[WARN] Table may not be created')
    
    # Cleanup temp file
    ssh.exec_command('rm -f /tmp/migrate_v8.sql')
    
    ssh.close()
    print('Database migration completed!')
    return True

if __name__ == '__main__':
    main()
