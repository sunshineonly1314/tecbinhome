import requests
import json

test_keys = [
    ('clawd-1769674485700-a389d6fb', 'd6fb - 正常秘钥'),
    ('clawd-1769674485654-5c8df9b3', 'f9b3 - 封禁秘钥'),
]

url = 'https://www.tecbinai.com/api/api/v1/license/verify'

results = []

for key, desc in test_keys:
    r = requests.post(
        url,
        json={
            'key': key,
            'deviceId': 'final-test',
            'deviceName': 'Test',
            'appVersion': '1.0.0',
            'osInfo': 'Windows',
            'shownNotificationIds': []
        },
        timeout=15
    )
    
    data = r.json()
    
    if data['code'] == 200 and data['data']:
        valid = data['data'].get('valid', False)
        error_msg = data['data'].get('errorMessage')
        tier = data['data'].get('license', {}).get('tier') if valid else None
        days = data['data'].get('license', {}).get('daysRemaining') if valid else None
        
        results.append({
            'key': key,
            'desc': desc,
            'valid': valid,
            'error': error_msg,
            'tier': tier,
            'days': days
        })

# 保存结果
with open('final_test_results.txt', 'w', encoding='utf-8') as f:
    f.write('Tecbinai API 验证测试结果\n')
    f.write('=' * 60 + '\n\n')
    
    for r in results:
        f.write(f"秘钥: {r['key']}\n")
        f.write(f"描述: {r['desc']}\n")
        f.write(f"有效: {r['valid']}\n")
        if r['valid']:
            f.write(f"等级: {r['tier']}\n")
            f.write(f"剩余天数: {r['days']}\n")
        else:
            f.write(f"错误信息: {r['error']}\n")
        f.write('\n')

print('Results saved to final_test_results.txt')
