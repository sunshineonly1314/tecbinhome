import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector

conn = mysql.connector.connect(**DB_CONFIG)
cursor = conn.cursor()

cursor.execute("SELECT key_value, status, revoke_reason FROM verification_keys WHERE id = 2165")
row = cursor.fetchone()
print(f'Key: {row[0]}')
print(f'Status: {row[1]}')
print(f'Revoke reason: {row[2]}')
print(f'Reason bytes: {[hex(ord(c)) for c in row[2]] if row[2] else None}')

cursor.close()
conn.close()
