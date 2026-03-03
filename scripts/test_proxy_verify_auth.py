import requests
import json

key = 'clawd-1769674485700-a389d6fb'
token = 'Bearer clawdskills_secret_token_2024'

# 测试 ClawdSkills Proxy 服务的验证接口
url = 'http://106.15.198.253/api/verify-key'

print(f'Testing: {url}')
print(f'Key: {key}')
print()

try:
    r = requests.post(
        url,
        json={'key': key},
        headers={'Authorization': token},
        timeout=10
    )
    print(f'Status: {r.status_code}')
    try:
        data = r.json()
        print(f'Response: {json.dumps(data, ensure_ascii=False, indent=2)}')
    except:
        print(f'Response: {r.text[:500]}')
except Exception as e:
    print(f'Error: {e}')
