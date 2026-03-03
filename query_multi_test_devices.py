#!/usr/bin/env python3
"""
查询使用过多个test激活码的设备
"""
import mysql.connector
from collections import defaultdict
from server_config import DB_CONFIG as config

def query_multi_test_devices():
    """查询使用过多个test激活码的设备"""
    try:
        # 连接数据库
        conn = mysql.connector.connect(**config)
        cursor = conn.cursor(dictionary=True)

        # 查询SQL
        query = """
        SELECT
            kd.device_id,
            kd.device_name,
            kd.device_fingerprint,
            kd.os_info,
            COUNT(DISTINCT vk.id) as test_key_count,
            GROUP_CONCAT(DISTINCT vk.key_value ORDER BY vk.key_value SEPARATOR ', ') as test_keys,
            GROUP_CONCAT(DISTINCT vk.status ORDER BY vk.status SEPARATOR ', ') as key_statuses,
            MAX(kd.last_active_at) as last_active
        FROM key_devices kd
        INNER JOIN verification_keys vk ON kd.key_id = vk.id
        WHERE vk.key_value LIKE 'test-%'
        GROUP BY kd.device_id, kd.device_name, kd.device_fingerprint, kd.os_info
        HAVING test_key_count > 1
        ORDER BY test_key_count DESC, last_active DESC
        """

        cursor.execute(query)
        results = cursor.fetchall()

        if not results:
            print("没有找到使用过多个test激活码的设备")
            return

        print(f"\n找到 {len(results)} 个设备使用过多个test激活码:\n")
        print("=" * 120)

        for idx, row in enumerate(results, 1):
            print(f"\n设备 #{idx}:")
            print(f"  设备ID: {row['device_id']}")
            print(f"  设备名称: {row['device_name'] or '未知'}")
            print(f"  设备指纹: {row['device_fingerprint'][:32] + '...' if row['device_fingerprint'] and len(row['device_fingerprint']) > 32 else row['device_fingerprint'] or '无'}")
            print(f"  操作系统: {row['os_info'] or '未知'}")
            print(f"  使用的test激活码数量: {row['test_key_count']}")
            print(f"  激活码列表: {row['test_keys']}")
            print(f"  激活码状态: {row['key_statuses']}")
            print(f"  最后活跃时间: {row['last_active']}")
            print("-" * 120)

        # 额外统计：按设备指纹分组
        print("\n\n按设备指纹分组统计:")
        print("=" * 120)

        query_by_fingerprint = """
        SELECT
            kd.device_fingerprint,
            COUNT(DISTINCT kd.device_id) as device_id_count,
            COUNT(DISTINCT vk.id) as test_key_count,
            GROUP_CONCAT(DISTINCT kd.device_id ORDER BY kd.device_id SEPARATOR ', ') as device_ids,
            GROUP_CONCAT(DISTINCT vk.key_value ORDER BY vk.key_value SEPARATOR ', ') as test_keys
        FROM key_devices kd
        INNER JOIN verification_keys vk ON kd.key_id = vk.id
        WHERE vk.key_value LIKE 'test-%'
          AND kd.device_fingerprint IS NOT NULL
          AND kd.device_fingerprint != ''
        GROUP BY kd.device_fingerprint
        HAVING test_key_count > 1
        ORDER BY test_key_count DESC
        """

        cursor.execute(query_by_fingerprint)
        fingerprint_results = cursor.fetchall()

        if fingerprint_results:
            for idx, row in enumerate(fingerprint_results, 1):
                print(f"\n指纹组 #{idx}:")
                print(f"  设备指纹: {row['device_fingerprint'][:32] + '...' if len(row['device_fingerprint']) > 32 else row['device_fingerprint']}")
                print(f"  相同指纹的设备ID数量: {row['device_id_count']}")
                print(f"  使用的test激活码数量: {row['test_key_count']}")
                print(f"  设备ID列表: {row['device_ids']}")
                print(f"  激活码列表: {row['test_keys']}")
                print("-" * 120)
        else:
            print("没有找到相同指纹使用多个test激活码的设备")

        cursor.close()
        conn.close()

    except mysql.connector.Error as err:
        print(f"数据库错误: {err}")
    except Exception as e:
        print(f"发生错误: {e}")

if __name__ == '__main__':
    query_multi_test_devices()
