import requests
import json

key = 'clawd-1769674485700-a389d6fb'

# 测试客户端实际调用的接口
url = 'https://www.tecbinai.com/api/api/v1/license/verify'

print(f'Testing: {url}')
print(f'Key: {key}')
print()

try:
    r = requests.post(
        url,
        json={
            'key': key,
            'deviceId': 'test-device-id',
            'deviceName': 'Test Device',
            'appVersion': '1.0.0',
            'osInfo': 'Windows 10',
            'shownNotificationIds': []
        },
        timeout=15
    )
    print(f'Status: {r.status_code}')
    try:
        data = r.json()
        # 保存到文件
        with open('license_verify_response.txt', 'w', encoding='utf-8') as f:
            f.write(f'URL: {url}\n')
            f.write(f'Key: {key}\n')
            f.write(f'Status Code: {r.status_code}\n')
            f.write(f'\nResponse:\n{json.dumps(data, ensure_ascii=False, indent=2)}\n')
        print('Response saved to license_verify_response.txt')
    except:
        print(f'Response: {r.text[:500]}')
except Exception as e:
    print(f'Error: {e}')
