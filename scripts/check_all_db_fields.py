import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

# 定义所有表和必需字段
required_fields = {
    'verification_keys': [
        'id', 'user_id', 'key_value', 'purchase_order_id', 'status',
        'expires_at', 'activated_at', 'use_count', 'max_use_count',
        'device_limit', 'last_verify_at', 'tier', 'revoke_reason', 'created_at'
    ],
    'key_devices': [
        'id', 'key_id', 'key_value', 'device_id', 'device_name',
        'device_fingerprint', 'os_info', 'app_version',
        'first_bind_at', 'last_active_at', 'is_active', 'unbind_at'
    ],
    'system_notifications': [
        'id', 'notification_type', 'title', 'content', 'priority',
        'display_style', 'target_tier', 'target_version_min', 'target_version_max',
        'action_text', 'action_url', 'action_type', 'start_time', 'end_time',
        'show_once', 'show_interval_hours', 'is_active', 'created_at', 'updated_at'
    ],
    'notification_read_log': [
        'id', 'key_value', 'device_id', 'notification_id', 'shown_at', 'action_taken'
    ],
    'feedback': [
        'id', 'content', 'contact', 'page', 'ip_address', 'user_agent',
        'status', 'admin_note', 'created_at', 'updated_at'
    ],
    'app_version_config': [
        'id', 'platform', 'min_version', 'latest_version', 'download_url',
        'update_message', 'force_update', 'is_active', 'created_at', 'updated_at'
    ],
    'request_nonce_log': [
        'id', 'nonce', 'key_value', 'used_at'
    ]
}

print('=' * 60)
print('Database Schema Check')
print('=' * 60)

missing_tables = []
missing_fields = []

for table, fields in required_fields.items():
    # 检查表是否存在
    cursor.execute(f"SHOW TABLES LIKE '{table}'")
    if not cursor.fetchone():
        missing_tables.append(table)
        print(f'\n[MISSING TABLE] {table}')
        continue
    
    # 获取表的所有字段
    cursor.execute(f"SHOW COLUMNS FROM {table}")
    existing_fields = {row[0] for row in cursor.fetchall()}
    
    # 检查缺失的字段
    for field in fields:
        if field not in existing_fields:
            missing_fields.append((table, field))
            print(f'[MISSING FIELD] {table}.{field}')
    
    # 显示表的所有字段
    print(f'\n[OK] {table}')
    print(f'    Fields: {", ".join(sorted(existing_fields))}')

print('\n' + '=' * 60)
print('Summary')
print('=' * 60)

if missing_tables:
    print(f'\nMissing tables ({len(missing_tables)}):')
    for t in missing_tables:
        print(f'  - {t}')

if missing_fields:
    print(f'\nMissing fields ({len(missing_fields)}):')
    for t, f in missing_fields:
        print(f'  - {t}.{f}')

if not missing_tables and not missing_fields:
    print('\nAll tables and fields are present!')

cursor.close()
conn.close()
