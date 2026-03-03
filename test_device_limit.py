# -*- coding: utf-8 -*-
import requests

BASE_URL = "https://www.tecbinai.com/api/api/v1/license"

print("=== Device Limit Test ===\n")

# Test 3rd device (should fail - limit is 2)
print("1. Try to bind 3rd device (should fail):")
payload = {
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "test-device-003",
    "deviceName": "Test PC 3",
    "appVersion": "1.0.0"
}
r = requests.post(f"{BASE_URL}/verify", json=payload, timeout=10)
data = r.json()
print(f"   Valid: {data.get('data', {}).get('valid')}")
print(f"   Error Code: {data.get('data', {}).get('errorCode')}")
print(f"   Error Message: {data.get('data', {}).get('errorMessage')}")

# Unbind one device
print("\n2. Unbind test-device-001:")
payload = {
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "test-device-001"
}
r = requests.post(f"{BASE_URL}/devices/unbind", json=payload, timeout=10)
print(f"   Status: {r.status_code}")
print(f"   Response: {r.json()}")

# Now try 3rd device again (should succeed)
print("\n3. Try to bind 3rd device again (should succeed):")
payload = {
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "test-device-003",
    "deviceName": "Test PC 3",
    "appVersion": "1.0.0"
}
r = requests.post(f"{BASE_URL}/verify", json=payload, timeout=10)
data = r.json()
print(f"   Valid: {data.get('data', {}).get('valid')}")
if data.get('data', {}).get('device'):
    print(f"   Bound Devices: {data['data']['device'].get('boundDevices')}")

# Check final device list
print("\n4. Final device list:")
r = requests.get(f"{BASE_URL}/devices?key=test-1738300800000-c7d8e9f0", timeout=10)
data = r.json()
if data.get('data'):
    print(f"   Bound Count: {data['data'].get('boundCount')}")
    for d in data['data'].get('devices', []):
        print(f"   - {d.get('deviceId')}: {d.get('deviceName')}")

print("\n=== Test Complete ===")
