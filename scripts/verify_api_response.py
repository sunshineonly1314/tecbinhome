import requests
import json

r = requests.post(
    'https://www.tecbinai.com/api/api/verify-key',
    json={'key': 'clawd-1769674485654-5c8df9b3'},
    timeout=15
)

data = r.json()
msg = data['data']['message']

# 保存到文件
with open('api_response.txt', 'w', encoding='utf-8') as f:
    f.write(f"Status: {r.status_code}\n")
    f.write(f"Valid: {data['data']['valid']}\n")
    f.write(f"Message: {msg}\n")
    f.write(f"Expected: 主板异常\n")
    f.write(f"Match: {msg == '主板异常'}\n")
    f.write(f"\nFull response:\n{json.dumps(data, ensure_ascii=False, indent=2)}\n")

print("Response saved to api_response.txt")
