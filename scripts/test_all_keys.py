import requests
import json

# 测试的秘钥列表
test_keys = [
    ('clawd-1769674485700-a389d6fb', '尾号 d6fb - 应该正常'),
    ('clawd-1769674485654-5c8df9b3', '尾号 f9b3 - 应该返回"主板异常"'),
]

url = 'https://www.tecbinai.com/api/api/v1/license/verify'

results = []

for key, desc in test_keys:
    print(f'\nTesting: {desc}')
    print(f'Key: {key}')
    
    try:
        r = requests.post(
            url,
            json={
                'key': key,
                'deviceId': 'test-check-device',
                'deviceName': 'Test Device',
                'appVersion': '1.0.0',
                'osInfo': 'Windows 10',
                'shownNotificationIds': []
            },
            timeout=15
        )
        
        data = r.json()
        
        if data['code'] == 200 and data['data']:
            valid = data['data'].get('valid', False)
            error_msg = data['data'].get('errorMessage')
            
            if valid:
                license_info = data['data'].get('license', {})
                print(f'  Result: VALID')
                print(f'  Tier: {license_info.get("tier")}')
                print(f'  Days remaining: {license_info.get("daysRemaining")}')
                results.append((key, 'VALID', None))
            else:
                print(f'  Result: INVALID')
                print(f'  Error: {error_msg}')
                results.append((key, 'INVALID', error_msg))
        else:
            print(f'  Result: ERROR')
            print(f'  Message: {data.get("message")}')
            results.append((key, 'ERROR', data.get('message')))
            
    except Exception as e:
        print(f'  Result: EXCEPTION')
        print(f'  Error: {e}')
        results.append((key, 'EXCEPTION', str(e)))

print('\n' + '=' * 60)
print('Summary')
print('=' * 60)

for key, status, msg in results:
    suffix = key[-8:]
    if status == 'VALID':
        print(f'[OK] {suffix}: Valid')
    elif status == 'INVALID':
        print(f'[BLOCKED] {suffix}: {msg}')
    else:
        print(f'[ERROR] {suffix}: {msg}')
