# -*- coding: utf-8 -*-
"""测试用户设备管理 API"""
import requests

BASE_URL = "https://www.tecbinai.com/api"

print("=== User Device Management API Test ===\n")

# 1. 登录获取 token
print("1. Login to get token:")
login_resp = requests.post(f"{BASE_URL}/auth/login", json={
    "username": "admin",
    "password": "admin123"
}, timeout=10)
login_data = login_resp.json()

if login_data.get('code') != 200:
    print(f"   Login failed: {login_data.get('message')}")
    print("   Trying to register...")
    reg_resp = requests.post(f"{BASE_URL}/auth/register", json={
        "username": "testuser",
        "password": "test123456",
        "nickname": "Test User"
    }, timeout=10)
    reg_data = reg_resp.json()
    print(f"   Register result: {reg_data}")
    exit()

token = login_data['data']['token']
print(f"   Token: {token[:20]}...")

headers = {"Authorization": f"Bearer {token}"}

# 2. 获取用户密钥列表
print("\n2. Get user keys:")
keys_resp = requests.get(f"{BASE_URL}/user/keys", headers=headers, timeout=10)
keys_data = keys_resp.json()
print(f"   Status: {keys_resp.status_code}")

if keys_data.get('code') == 200 and keys_data.get('data'):
    keys = keys_data['data']
    print(f"   Found {len(keys)} keys")
    
    if keys:
        key = keys[0]
        key_id = key['id']
        print(f"   First key: id={key_id}, value={key['keyValue'][:20]}...")
        
        # 3. 获取密钥绑定的设备
        print(f"\n3. Get devices for key {key_id}:")
        devices_resp = requests.get(f"{BASE_URL}/user/keys/{key_id}/devices", headers=headers, timeout=10)
        devices_data = devices_resp.json()
        print(f"   Status: {devices_resp.status_code}")
        print(f"   Response: {devices_data}")
        
        if devices_data.get('code') == 200 and devices_data.get('data'):
            device_info = devices_data['data']
            print(f"   Device Limit: {device_info.get('deviceLimit')}")
            print(f"   Bound Count: {device_info.get('boundCount')}")
            for d in device_info.get('devices', []):
                print(f"   - {d.get('deviceId')[:16]}...: {d.get('deviceName')}")
else:
    print(f"   Response: {keys_data}")

print("\n=== Test Complete ===")
