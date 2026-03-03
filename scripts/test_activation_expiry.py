#!/usr/bin/env python3
"""
测试激活码有效期修复
验证激活码的有效期是从首次激活开始计算，而不是从生成日开始
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import DB_CONFIG, SERVER_HOST

import requests
import time
import uuid
import hashlib
import hmac
import pymysql
from datetime import datetime, timedelta

# 配置
API_BASE = f"http://{SERVER_HOST}:8080"

def generate_test_key():
    """生成测试激活码"""
    ts = int(time.time() * 1000)
    rand = uuid.uuid4().hex[:8]
    return f"test-{ts}-{rand}"

def insert_key_to_db(key_value):
    """插入测试激活码到数据库（expires_at为NULL）"""
    conn = pymysql.connect(**DB_CONFIG)
    cursor = conn.cursor()
    try:
        sql = """
        INSERT INTO verification_keys
        (key_value, status, expires_at, activated_at, use_count, max_use_count, device_limit, tier, created_at)
        VALUES (%s, 'active', NULL, NULL, 0, 999, 1, 'test', NOW())
        """
        cursor.execute(sql, (key_value,))
        conn.commit()
        print(f"[OK] 激活码已插入数据库: {key_value}")
        return True
    except Exception as e:
        print(f"[ERROR] 插入数据库失败: {e}")
        conn.rollback()
        return False
    finally:
        cursor.close()
        conn.close()

def query_key_info(key_value):
    """查询激活码信息"""
    conn = pymysql.connect(**DB_CONFIG)
    cursor = conn.cursor(pymysql.cursors.DictCursor)
    try:
        sql = """
        SELECT key_value, status, expires_at, activated_at, created_at
        FROM verification_keys
        WHERE key_value = %s
        """
        cursor.execute(sql, (key_value,))
        result = cursor.fetchone()
        return result
    finally:
        cursor.close()
        conn.close()

def verify_license(key_value, device_id):
    """调用激活接口"""
    url = f"{API_BASE}/api/license/verify"

    payload = {
        "key": key_value,
        "deviceId": device_id,
        "deviceName": "Test-Device",
        "osInfo": "Windows 11",
        "appVersion": "2026.2.1"
    }

    try:
        response = requests.post(url, json=payload, timeout=10)
        return response.json()
    except Exception as e:
        print(f"❌ API调用失败: {e}")
        return None

def test_activation_expiry():
    """测试激活码有效期逻辑"""
    print("=" * 80)
    print("测试：激活码有效期从首次激活开始计算")
    print("=" * 80)

    # 1. 生成测试激活码
    test_key = generate_test_key()
    device_id = hashlib.md5(f"test-device-{time.time()}".encode()).hexdigest()[:32]

    print(f"\n[步骤1] 生成测试激活码")
    print(f"  激活码: {test_key}")
    print(f"  设备ID: {device_id}")

    # 2. 插入数据库（expires_at=NULL）
    print(f"\n[步骤2] 插入数据库（expires_at=NULL）")
    if not insert_key_to_db(test_key):
        return False

    # 3. 查询初始状态
    print(f"\n[步骤3] 查询初始状态")
    info_before = query_key_info(test_key)
    print(f"  状态: {info_before['status']}")
    print(f"  expires_at: {info_before['expires_at']}")
    print(f"  activated_at: {info_before['activated_at']}")
    print(f"  created_at: {info_before['created_at']}")

    if info_before['expires_at'] is not None:
        print("  [ERROR] expires_at应该为NULL")
        return False
    print("  [OK] expires_at为NULL，符合预期")

    # 4. 首次激活（调用verify接口）
    print(f"\n[步骤4] 首次激活")
    activation_time = datetime.now()
    print(f"  激活时间: {activation_time.strftime('%Y-%m-%d %H:%M:%S')}")

    response = verify_license(test_key, device_id)
    if not response:
        return False

    print(f"  API响应: {response.get('success')}")
    if not response.get('success'):
        print(f"  错误: {response.get('message')}")
        return False

    # 5. 查询激活后的状态
    print(f"\n[步骤5] 查询激活后的状态")
    time.sleep(1)  # 等待数据库更新
    info_after = query_key_info(test_key)

    print(f"  状态: {info_after['status']}")
    print(f"  expires_at: {info_after['expires_at']}")
    print(f"  activated_at: {info_after['activated_at']}")

    # 6. 验证有效期
    print(f"\n[步骤6] 验证有效期")

    if info_after['expires_at'] is None:
        print("  ❌ expires_at仍然为NULL，激活逻辑未生效")
        return False

    if info_after['activated_at'] is None:
        print("  ❌ activated_at仍然为NULL")
        return False

    # 计算有效期应该是 activated_at + 7天
    expected_expires = info_after['activated_at'] + timedelta(days=7)
    actual_expires = info_after['expires_at']

    print(f"  激活时间: {info_after['activated_at']}")
    print(f"  预期过期: {expected_expires}")
    print(f"  实际过期: {actual_expires}")

    # 允许1分钟的误差
    time_diff = abs((actual_expires - expected_expires).total_seconds())
    if time_diff > 60:
        print(f"  ❌ 有效期计算错误，误差: {time_diff}秒")
        return False

    print(f"  ✅ 有效期计算正确（误差{time_diff:.0f}秒）")

    # 7. 验证剩余天数
    license_info = response.get('license', {})
    days_remaining = license_info.get('daysRemaining')
    print(f"\n[步骤7] 验证API返回的剩余天数")
    print(f"  剩余天数: {days_remaining}")

    if days_remaining is None:
        print("  ❌ API未返回剩余天数")
        return False

    if days_remaining < 6 or days_remaining > 7:
        print(f"  ❌ 剩余天数错误，应该接近7天")
        return False

    print(f"  ✅ 剩余天数正确")

    print("\n" + "=" * 80)
    print("✅ 测试通过！激活码有效期从首次激活开始计算")
    print("=" * 80)

    return True

if __name__ == '__main__':
    success = test_activation_expiry()
    exit(0 if success else 1)
