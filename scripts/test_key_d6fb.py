import requests
import json

key = 'clawd-1769674485700-a389d6fb'

r = requests.post(
    'https://www.tecbinai.com/api/api/verify-key',
    json={'key': key},
    timeout=15
)

data = r.json()

with open('test_d6fb_response.txt', 'w', encoding='utf-8') as f:
    f.write(f'Key: {key}\n')
    f.write(f'Status Code: {r.status_code}\n')
    f.write(f'Valid: {data["data"]["valid"]}\n')
    f.write(f'Message: {data["data"]["message"]}\n')
    f.write(f'\nFull response:\n{json.dumps(data, ensure_ascii=False, indent=2)}\n')

print('Response saved to test_d6fb_response.txt')
