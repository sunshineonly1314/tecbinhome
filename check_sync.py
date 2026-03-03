import pymysql
from server_config import DB_CONFIG

conn = pymysql.connect(**DB_CONFIG)
cursor = conn.cursor()

cursor.execute("SELECT * FROM sync_state WHERE sync_type = 'skills_proxy'")
row = cursor.fetchone()
if row:
    print("=== Sync State ===")
    print(f"Last Version: {row[2]}")
    print(f"Last Sync Time: {row[3]}")
    print(f"Last Sync Count: {row[4]}")
    print(f"Status: {row[5]}")
    print(f"Remark: {row[6]}")

cursor.execute("SELECT COUNT(*) FROM skills WHERE enabled = 1 AND deleted = 0")
print(f"\nTotal active skills: {cursor.fetchone()[0]}")

cursor.execute("SELECT COUNT(*) FROM skills WHERE last_commit_sha IS NOT NULL AND enabled = 1 AND deleted = 0")
print(f"Skills with sha256: {cursor.fetchone()[0]}")

cursor.close()
conn.close()
