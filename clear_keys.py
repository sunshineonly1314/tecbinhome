import pymysql
from server_config import DB_CONFIG
conn = pymysql.connect(**DB_CONFIG)
cur = conn.cursor()
cur.execute('DELETE FROM verification_keys')
conn.commit()
print(f'Deleted {cur.rowcount} records')
conn.close()
