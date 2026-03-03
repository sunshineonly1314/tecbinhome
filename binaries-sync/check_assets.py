#!/usr/bin/env python3
"""Check actual GitHub Release asset names"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import json

client = paramiko.SSHClient()
client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
client.connect(SERVER_HOST, username='root', password=SERVER_PASSWORD)

repos = [
    ("remindctl", "steipete/remindctl"),
    ("memo", "antoniorodr/memo"),
    ("imsg", "steipete/imsg"),
    ("camsnap", "steipete/camsnap"),
    ("sag", "steipete/sag"),
    ("songsee", "steipete/songsee"),
    ("gog", "steipete/gogcli"),
    ("spogo", "steipete/spogo"),
]

for name, repo in repos:
    print(f"\n{'='*50}")
    print(f"{name} ({repo})")
    print('='*50)
    
    cmd = f"curl -s https://api.github.com/repos/{repo}/releases/latest"
    stdin, stdout, stderr = client.exec_command(cmd)
    data = stdout.read().decode()
    
    try:
        release = json.loads(data)
        version = release.get('tag_name', 'N/A')
        print(f"Version: {version}")
        print("Assets:")
        for asset in release.get('assets', []):
            print(f"  - {asset['name']}")
    except:
        print(f"Error: {data[:200]}")

client.close()
