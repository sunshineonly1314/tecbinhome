# -*- coding: utf-8 -*-
import paramiko
import json
import requests

BASE_URL = 'https://www.tecbinai.com/api/api/v1/support/qrcode'
REAL_KEY = 'clawd-1769674483264-1a332b73'

def test(name, payload):
    print(f'\n=== Test: {name} ===')
    print(f'Request: {json.dumps(payload, ensure_ascii=False)}')
    resp = requests.post(BASE_URL, json=payload, timeout=15)
    data = resp.json()
    # Truncate base64 in output
    if data.get('data') and data['data'].get('base64'):
        b64 = data['data']['base64']
        data['data']['base64'] = b64[:60] + '...[truncated]'
    print(f'Response: {json.dumps(data, ensure_ascii=False, indent=2)}')
    return data

# Test 1: Invalid key
test('Invalid key', {
    'key': 'fake-key',
    'deviceId': 'device-123',
    'keyType': 'test'
})

# Test 2: Valid key, test type
r2 = test('Valid key, test type', {
    'key': REAL_KEY,
    'deviceId': 'device-abcdef123456',
    'keyType': 'test'
})

# Test 3: Valid key, standard type
r3 = test('Valid key, standard type', {
    'key': REAL_KEY,
    'deviceId': 'device-abcdef123456',
    'keyType': 'standard'
})

# Test 4: Same deviceId returns same group (idempotent)
r4 = test('Idempotent check (same device)', {
    'key': REAL_KEY,
    'deviceId': 'device-abcdef123456',
    'keyType': 'test'
})

# Compare groupName with test 2
if r2.get('data') and r4.get('data'):
    same = r2['data'].get('groupName') == r4['data'].get('groupName')
    print(f'\n  Idempotent: same groupName = {same}')

# Test 5: 304 with matching version
version = r2.get('data', {}).get('version') if r2.get('data') else None
if version:
    r5 = test('304 with matching version', {
        'key': REAL_KEY,
        'deviceId': 'device-abcdef123456',
        'keyType': 'test',
        'currentVersion': version
    })
    print(f'\n  notModified = {r5.get("notModified")}')

# Test 6: 304 with old version (should return full data)
test('Stale version (should return data)', {
    'key': REAL_KEY,
    'deviceId': 'device-abcdef123456',
    'keyType': 'test',
    'currentVersion': 'v20250101000000'
})

# Test 7: Missing required fields
test('Missing deviceId', {
    'key': REAL_KEY,
    'keyType': 'test'
})

print('\n=== All tests complete ===')
