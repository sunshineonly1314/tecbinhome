import pymysql
from server_config import DB_CONFIG as db_config

license_keys = [
    'clawd-1769674484799-eafbe293',
    'clawd-1769674487810-ee16da77'
]

try:
    # 连接数据库
    conn = pymysql.connect(**db_config)
    cursor = conn.cursor()

    print("查询激活码绑定的设备数量：\n")

    for license_key in license_keys:
        # 查询设备数量
        sql = "SELECT COUNT(*) FROM device_info WHERE license_key = %s"
        cursor.execute(sql, (license_key,))
        count = cursor.fetchone()[0]

        print(f"激活码: {license_key}")
        print(f"绑定设备数: {count}")

        # 查询具体设备信息
        if count > 0:
            sql_detail = """
            SELECT device_id, device_name, bind_time
            FROM device_info
            WHERE license_key = %s
            ORDER BY bind_time
            """
            cursor.execute(sql_detail, (license_key,))
            devices = cursor.fetchall()
            print(f"设备详情:")
            for device in devices:
                device_id, device_name, bind_time = device
                print(f"  - 设备ID: {device_id}, 设备名: {device_name}, 绑定时间: {bind_time}")

        print("-" * 80)

    cursor.close()
    conn.close()

except Exception as e:
    print(f"查询失败: {e}")
