# -*- coding: utf-8 -*-
import urllib.request, json

url = 'https://www.obplugins.cn/api/api/v1/capability-cards.json'
data = json.loads(urllib.request.urlopen(url).read())

print(f'Total cards: {len(data["cards"])}')
print(f'publishedAt: {data["publishedAt"]}')
print()

keywords = ['kimi', 'glm-5', 'glm5']
print('=== Kimi / GLM-5 相关模型 ===')
for c in data['cards']:
    mid = c['modelId'].lower()
    name = c['displayName'].lower()
    if any(kw in mid or kw in name for kw in keywords):
        caps = dict(c['capabilities'])
        print(f"  {c['provider']}:{c['modelId']} - {c['displayName']} | {c['strengthTier']} | {caps}")
