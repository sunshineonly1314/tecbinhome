#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
解绑测试设备
"""
import requests

KEY = 'clawd-1769674484039-b5fdc25b'

# 要解绑的设备ID
devices_to_unbind = [
    'debug-rsa-test-1770175043',
    'debug-test-1770174965'
]

print("=" * 60)
print("解绑测试设备")
print("=" * 60)

for device_id in devices_to_unbind:
    print(f"\n解绑设备: {device_id}")
    
    r = requests.post(
        'https://www.tecbinai.com/api/api/v1/license/devices/unbind',
        json={
            'key': KEY,
            'deviceId': device_id
        },
        timeout=10
    )
    
    print(f"HTTP Status: {r.status_code}")
    data = r.json()
    print(f"Response: {data}")
    
    result = data.get('data', {})
    if result.get('success'):
        print(f"✓ 解绑成功!")
    else:
        print(f"✗ 解绑失败: {result.get('errorMessage')}")
        if result.get('cooldownRemainingHours'):
            print(f"  冷却剩余: {result.get('cooldownRemainingHours')} 小时")

print("\n" + "=" * 60)
print("完成")
print("=" * 60)
