#!/usr/bin/env python3
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import json

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

tools = [
    ('gifgrep', 'steipete/gifgrep'),
    ('memo', 'antoniorodr/memo'),
    ('songsee', 'steipete/songsee'),
]

for name, repo in tools:
    print(f'=== {name} ({repo}) ===')
    stdin, stdout, stderr = client.exec_command(f'curl -s https://api.github.com/repos/{repo}/releases/latest')
    data = stdout.read().decode()
    try:
        release = json.loads(data)
        if 'message' in release:
            print(f'  Error: {release["message"]}')
        else:
            version = release.get('tag_name', 'N/A')
            assets = release.get('assets', [])
            print(f'  Version: {version}')
            print(f'  Assets ({len(assets)}):')
            for a in assets:
                print(f'    - {a["name"]}')
            if not assets:
                print('    (No downloadable assets)')
    except Exception as e:
        print(f'  Failed: {e}')
    print()

client.close()
