# -*- coding: utf-8 -*-
import requests
import json

BASE_URL = "https://www.tecbinai.com/api/api/v1/license"

print("=== API Test ===\n")

# 1. Health check
print("1. Health Check:")
try:
    r = requests.get(f"{BASE_URL}/health", timeout=10)
    print(f"   Status: {r.status_code}")
    print(f"   Response: {r.json()}\n")
except Exception as e:
    print(f"   Error: {e}\n")

# 2. Verify test key
print("2. Verify Test Key:")
try:
    payload = {
        "key": "test-1738300800000-c7d8e9f0",
        "deviceId": "test-device-001",
        "deviceName": "Test PC",
        "appVersion": "1.0.0"
    }
    r = requests.post(f"{BASE_URL}/verify", json=payload, timeout=10)
    print(f"   Status: {r.status_code}")
    data = r.json()
    print(f"   Valid: {data.get('data', {}).get('valid')}")
    if data.get('data', {}).get('license'):
        license = data['data']['license']
        print(f"   Tier: {license.get('tier')}")
        print(f"   Days Remaining: {license.get('daysRemaining')}")
        print(f"   Features: {license.get('features')}")
    if data.get('data', {}).get('device'):
        device = data['data']['device']
        print(f"   Device Limit: {device.get('deviceLimit')}")
        print(f"   Bound Devices: {device.get('boundDevices')}")
    if data.get('data', {}).get('errorCode'):
        print(f"   Error Code: {data['data']['errorCode']}")
        print(f"   Error Message: {data['data']['errorMessage']}")
    print()
except Exception as e:
    print(f"   Error: {e}\n")

# 3. Verify with second device
print("3. Verify Second Device:")
try:
    payload = {
        "key": "test-1738300800000-c7d8e9f0",
        "deviceId": "test-device-002",
        "deviceName": "Test PC 2",
        "appVersion": "1.0.0"
    }
    r = requests.post(f"{BASE_URL}/verify", json=payload, timeout=10)
    data = r.json()
    print(f"   Valid: {data.get('data', {}).get('valid')}")
    if data.get('data', {}).get('device'):
        print(f"   Bound Devices: {data['data']['device'].get('boundDevices')}")
    print()
except Exception as e:
    print(f"   Error: {e}\n")

# 4. Test invalid key
print("4. Test Invalid Key:")
try:
    payload = {
        "key": "invalid-key-12345",
        "deviceId": "test-device-001",
        "appVersion": "1.0.0"
    }
    r = requests.post(f"{BASE_URL}/verify", json=payload, timeout=10)
    data = r.json()
    print(f"   Valid: {data.get('data', {}).get('valid')}")
    print(f"   Error Code: {data.get('data', {}).get('errorCode')}")
    print(f"   Error Message: {data.get('data', {}).get('errorMessage')}")
    print()
except Exception as e:
    print(f"   Error: {e}\n")

# 5. Get devices list
print("5. Get Devices List:")
try:
    r = requests.get(f"{BASE_URL}/devices?key=test-1738300800000-c7d8e9f0&deviceId=test-device-001", timeout=10)
    data = r.json()
    if data.get('data'):
        print(f"   Device Limit: {data['data'].get('deviceLimit')}")
        print(f"   Bound Count: {data['data'].get('boundCount')}")
        for d in data['data'].get('devices', []):
            print(f"   - {d.get('deviceId')}: {d.get('deviceName')}")
    print()
except Exception as e:
    print(f"   Error: {e}\n")

print("=== Test Complete ===")
