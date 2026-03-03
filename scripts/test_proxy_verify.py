import requests
import json

key = 'clawd-1769674485700-a389d6fb'

# 测试 ClawdSkills Proxy 服务的验证接口
endpoints = [
    'http://106.15.198.253/api/verify-key',
    'http://106.15.198.253/api/api/verify-key',
    'http://106.15.198.253/verify-key',
]

for url in endpoints:
    print(f'Testing: {url}')
    try:
        r = requests.post(
            url,
            json={'key': key},
            timeout=10
        )
        print(f'  Status: {r.status_code}')
        try:
            data = r.json()
            print(f'  Response: {json.dumps(data, ensure_ascii=False)}')
        except:
            print(f'  Response: {r.text[:200]}')
    except Exception as e:
        print(f'  Error: {e}')
    print()
