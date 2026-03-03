"""配置服务器 RSA 私钥环境变量并重启服务"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import time

# 服务器配置
SERVER = SERVER_HOST
USER = "root"
PASSWORD = SERVER_PASSWORD

# RSA 私钥
RSA_PRIVATE_KEY = "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQCQO0dKF22N8Kimi+kJwhGGLIUeilaxyWv7slD5zgjPY0h1asKgCRJRNKnbh8leZVCHbubwSr0m8Zf/AylDwfr74ik7ToFcLKTWBip/xCproJ0YxDRrKAKrppN5tBCoMEYgIfu73zl+R1NEPPrbHIZRtgogk9mRHJxkIZnmky/CHEpxJnqJ+ka4GECXEuoelrH2xSCy1ZYE4xYSvtKlsvQETTzUBLGRe5BJIYNAVDNRn3xmhWhg6ad4iNT/okc4CEsMDVH2oTLsoqlvcVXQNCY9aAb22AtmTUzvKnfGK073xmsy1YuY009S1C98zW+W9Ejsi3QGgZWc+rk/712/OZKdAgMBAAECggEADgIn6CcS3aqeYsCrg2ZdN9wqmL8EcROYYJOe4EhV3DivILJcEVmYNRlplvgfA4NRGTpZBUUpDneAFQVcVGeqhhze9tLm5wox/1SNe6fUm+v3XiCuW6sA6WWOJM+rn35CzVunnMVvStfIG1RV5AKm/BgzbxsVEk5GVUZbMYUhqhdaguKzJ/bIjL9RyLR7xuAEP3mwZBURkyk4UCURvXs/WzSHcW0O1Um5fNTCz4qfTdLT2JyveErX0R/rdZdBbF3oWJ4YoI9Mmi0n7pGwK31VH3kRnXl4zfVSn99tlfPWVyMe840tghv4fbcBfpE6ccdDf/ptaN/qLX0D4lkVCPLQsQKBgQDBQoZxi3mnQArGMl1ZO1I8mt3IWOeGuPA+o9iACBUJnGnpg5ACjhZ6Ee4rFmj6HP6wfdN7LOEFP2M7Ma1nPjRMiHDaQltHVKznnADiYHeLo9vBTESUcieUuJ0yfeo3mFXpkwaVVu3V9DQuEp9kZDMFsd5fvBzQMg315OO91Cz3jQKBgQC/Dhmfp9glyXrhgJRyZdrPU+xB1AEd793orqkdb1YIJjIlwjvIyhTUefkh9RMYnFsmzg8jsKNE2PcVuhmiSTnZRVhtqdbkFXN3IaEGbW8jh/RqAHqeXEcT0Ah4osdjhv7tFLAaHFArXmJDDFdoagRD6coxGt9lFqjcCP3BCWj7UQKBgEhZtmlVtPKHSEFQ45+fVLc5pyP1HKBUJiTdRBUScYXKl+ADD+vU89c5VTeuSRixuCusv3qSn59OTsD/ZRKMuBmaztz3EKMQsTZ4MeCOCtMtQf0Ip3gHkIfd4YPgncm4bxlloIZSJ/H8XXiOIjv8QxmzsDOZAhRzWMSgrx4HC9qVAoGBAKF9JpV3xtCxy+b9yvwjMd9bHXDK5SLL1DNQJuwVZo++0VZvJh9jCFZMvxM/1qNPzhAvzkYpkOepyLgZtH8jC/2lisgu7c+efhmtWDFZoL5UtXg/7WUbtIx/pBlr5cMvoRz+BpgbZHwz7DSmIt/D9NT+sQPupfMJQzOxeeOHs6/xAoGAGlbsfbQJKevfeF026NXyk3lcX8G59FMD91AnEAszz4dnwJ75W2+8dXekyctQ0k/5wSoPZI57BD8kweD3zQEMLtbTNnRDiHNSseqQlSl2+AZyKbd9xIjIX8dwxCmFoGCHju5DtP2iKY7JJciB3djZ8st0SrT+II+L5CAFoGBkZjY="

def main():
    print("=" * 50)
    print("  Configure RSA Private Key on Server")
    print("=" * 50)
    
    # Connect
    print("\nConnecting to server...")
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(SERVER, username=USER, password=PASSWORD)
    print("Connected!")
    
    # 1. Add environment variable to /etc/environment
    print("\n1. Configuring environment variable...")
    env_line = f'LICENSE_RSA_PRIVATE_KEY="{RSA_PRIVATE_KEY}"'
    
    # Check if already exists
    stdin, stdout, stderr = ssh.exec_command('grep "LICENSE_RSA_PRIVATE_KEY" /etc/environment')
    if stdout.read().decode().strip():
        print("   Environment variable already exists, updating...")
        ssh.exec_command(f"sed -i '/LICENSE_RSA_PRIVATE_KEY/d' /etc/environment")
    
    # Add new line
    ssh.exec_command(f'echo \'{env_line}\' >> /etc/environment')
    print("   Added to /etc/environment")
    
    # 2. Create startup script with env var
    print("\n2. Creating startup script...")
    startup_script = f'''#!/bin/bash
export LICENSE_RSA_PRIVATE_KEY="{RSA_PRIVATE_KEY}"
cd /root/tecbinai
nohup java -jar -Dspring.profiles.active=prod tecbinai-backend-1.0.0.jar > logs/app.log 2>&1 &
echo $! > app.pid
'''
    
    # Write startup script
    sftp = ssh.open_sftp()
    with sftp.file('/root/tecbinai/start.sh', 'w') as f:
        f.write(startup_script)
    ssh.exec_command('chmod +x /root/tecbinai/start.sh')
    print("   Created /root/tecbinai/start.sh")
    
    # 3. Restart service with new env
    print("\n3. Restarting service...")
    
    # Stop old process
    ssh.exec_command('pkill -f tecbinai-backend')
    time.sleep(2)
    
    # Start with new script
    stdin, stdout, stderr = ssh.exec_command('cd /root/tecbinai && ./start.sh')
    time.sleep(3)
    
    # Check if running
    stdin, stdout, stderr = ssh.exec_command('pgrep -f tecbinai-backend')
    pid = stdout.read().decode().strip()
    if pid:
        print(f"   Service started! PID: {pid}")
    else:
        print("   WARNING: Service may not have started")
    
    # 4. Wait and verify
    print("\n4. Waiting for startup (15s)...")
    time.sleep(15)
    
    # Check logs for RSA
    print("\n5. Checking RSA status in logs...")
    stdin, stdout, stderr = ssh.exec_command('tail -50 /root/tecbinai/logs/app.log | grep -i "RSA"')
    log_output = stdout.read().decode()
    if log_output:
        for line in log_output.strip().split('\n'):
            print(f"   {line}")
    else:
        print("   No RSA log entries found yet")
    
    # 6. Test token API
    print("\n6. Testing /token API...")
    import requests
    import hashlib
    import hmac
    import uuid
    
    test_key = "test-79i6meju"
    device_id = "8aa555feb64895d4d3d50165b5f8f9e7"
    timestamp = int(time.time() * 1000)
    nonce = uuid.uuid4().hex[:16]
    
    sign_content = f"{test_key}|{device_id}|{timestamp}|{nonce}"
    sign = hmac.new(test_key.encode(), sign_content.encode(), hashlib.sha256).hexdigest()
    
    try:
        resp = requests.post(
            "https://www.tecbinai.com/api/api/v1/license/token",
            json={
                "licenseKey": test_key,
                "deviceId": device_id,
                "timestamp": timestamp,
                "nonce": nonce,
                "sign": sign
            },
            timeout=10
        )
        data = resp.json()
        if data.get("data", {}).get("success"):
            token = data["data"]["token"]
            sig = token.get("signature", "")
            print(f"   SUCCESS! Token issued")
            print(f"   TokenId: {token['tokenId']}")
            print(f"   Signature: {sig[:50]}..." if sig else "   Signature: null (RSA not configured)")
        else:
            print(f"   Failed: {data.get('data', {}).get('errorMessage', 'Unknown error')}")
    except Exception as e:
        print(f"   Error: {e}")
    
    ssh.close()
    print("\n" + "=" * 50)
    print("  Configuration Complete!")
    print("=" * 50)

if __name__ == "__main__":
    main()
