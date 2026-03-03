import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG

import mysql.connector
import time
from datetime import datetime

KEY_VALUE = "test-exp5m-j5uy"

def check_key_status():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor(dictionary=True)
    
    cursor.execute('''
        SELECT key_value, status, expires_at, use_count, max_use_count,
               CASE 
                   WHEN expires_at < NOW() THEN 'EXPIRED'
                   ELSE 'VALID'
               END as expire_check,
               TIMESTAMPDIFF(SECOND, NOW(), expires_at) as seconds_remaining
        FROM verification_keys 
        WHERE key_value = %s
    ''', (KEY_VALUE,))
    
    result = cursor.fetchone()
    cursor.close()
    conn.close()
    return result

print(f"=== Heartbeat Monitor Started ===", flush=True)
print(f"Monitoring Key: {KEY_VALUE}", flush=True)
print(f"Interval: 30s", flush=True)
print("-" * 50, flush=True)

check_count = 0
while True:
    check_count += 1
    now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    result = check_key_status()
    
    if result:
        seconds = result['seconds_remaining'] if result['seconds_remaining'] else 0
        status_mark = "[OK]" if result['expire_check'] == 'VALID' else "[EXPIRED]"
        
        print(f"[{now}] Check #{check_count}", flush=True)
        print(f"  Status: {result['status']}", flush=True)
        print(f"  Expire: {status_mark} {result['expire_check']}", flush=True)
        print(f"  Remaining: {seconds}s ({seconds//60}m {seconds%60}s)", flush=True)
        print(f"  Expires: {result['expires_at']}", flush=True)
        print("-" * 50, flush=True)
        sys.stdout.flush()
        
        # If expired, continue checking a few more times
        if seconds <= 0:
            print(">>> KEY EXPIRED! <<<")
            if check_count > 15:  # ~7.5 min total
                print("\n=== Monitoring Complete ===")
                break
    else:
        print(f"[{now}] Key not found!")
        break
    
    time.sleep(30)
