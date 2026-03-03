"""
RSA 签名升级部署脚本
1. 上传新的 JAR 到服务器
2. 配置 RSA 私钥环境变量
3. 重启服务
4. 验证 API
"""

import sys, os
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

import paramiko
import time
import requests

# 服务器配置
SERVER = SERVER_HOST
USER = "root"
PASSWORD = SERVER_PASSWORD
DEPLOY_DIR = "/root/tecbinai"

# 本地路径
LOCAL_JAR = r"d:\codeknowledge\tecbinaihome\backend\target\tecbinai-backend-1.0.0.jar"

# RSA 私钥
RSA_PRIVATE_KEY = "MIIEvQIBADANBgkqhkiG9w0BAQEFAASCBKcwggSjAgEAAoIBAQCQO0dKF22N8Kimi+kJwhGGLIUeilaxyWv7slD5zgjPY0h1asKgCRJRNKnbh8leZVCHbubwSr0m8Zf/AylDwfr74ik7ToFcLKTWBip/xCproJ0YxDRrKAKrppN5tBCoMEYgIfu73zl+R1NEPPrbHIZRtgogk9mRHJxkIZnmky/CHEpxJnqJ+ka4GECXEuoelrH2xSCy1ZYE4xYSvtKlsvQETTzUBLGRe5BJIYNAVDNRn3xmhWhg6ad4iNT/okc4CEsMDVH2oTLsoqlvcVXQNCY9aAb22AtmTUzvKnfGK073xmsy1YuY009S1C98zW+W9Ejsi3QGgZWc+rk/712/OZKdAgMBAAECggEADgIn6CcS3aqeYsCrg2ZdN9wqmL8EcROYYJOe4EhV3DivILJcEVmYNRlplvgfA4NRGTpZBUUpDneAFQVcVGeqhhze9tLm5wox/1SNe6fUm+v3XiCuW6sA6WWOJM+rn35CzVunnMVvStfIG1RV5AKm/BgzbxsVEk5GVUZbMYUhqhdaguKzJ/bIjL9RyLR7xuAEP3mwZBURkyk4UCURvXs/WzSHcW0O1Um5fNTCz4qfTdLT2JyveErX0R/rdZdBbF3oWJ4YoI9Mmi0n7pGwK31VH3kRnXl4zfVSn99tlfPWVyMe840tghv4fbcBfpE6ccdDf/ptaN/qLX0D4lkVCPLQsQKBgQDBQoZxi3mnQArGMl1ZO1I8mt3IWOeGuPA+o9iACBUJnGnpg5ACjhZ6Ee4rFmj6HP6wfdN7LOEFP2M7Ma1nPjRMiHDaQltHVKznnADiYHeLo9vBTESUcieUuJ0yfeo3mFXpkwaVVu3V9DQuEp9kZDMFsd5fvBzQMg315OO91Cz3jQKBgQC/Dhmfp9glyXrhgJRyZdrPU+xB1AEd793orqkdb1YIJjIlwjvIyhTUefkh9RMYnFsmzg8jsKNE2PcVuhmiSTnZRVhtqdbkFXN3IaEGbW8jh/RqAHqeXEcT0Ah4osdjhv7tFLAaHFArXmJDDFdoagRD6coxGt9lFqjcCP3BCWj7UQKBgEhZtmlVtPKHSEFQ45+fVLc5pyP1HKBUJiTdRBUScYXKl+ADD+vU89c5VTeuSRixuCusv3qSn59OTsD/ZRKMuBmaztz3EKMQsTZ4MeCOCtMtQf0Ip3gHkIfd4YPgncm4bxlloIZSJ/H8XXiOIjv8QxmzsDOZAhRzWMSgrx4HC9qVAoGBAKF9JpV3xtCxy+b9yvwjMd9bHXDK5SLL1DNQJuwVZo++0VZvJh9jCFZMvxM/1qNPzhAvzkYpkOepyLgZtH8jC/2lisgu7c+efhmtWDFZoL5UtXg/7WUbtIx/pBlr5cMvoRz+BpgbZHwz7DSmIt/D9NT+sQPupfMJQzOxeeOHs6/xAoGAGlbsfbQJKevfeF026NXyk3lcX8G59FMD91AnEAszz4dnwJ75W2+8dXekyctQ0k/5wSoPZI57BD8kweD3zQEMLtbTNnRDiHNSseqQlSl2+AZyKbd9xIjIX8dwxCmFoGCHju5DtP2iKY7JJciB3djZ8st0SrT+II+L5CAFoGBkZjY="

def main():
    print("=" * 60)
    print("RSA Signature Upgrade Deployment")
    print("=" * 60)
    
    # 检查 JAR 文件
    if not os.path.exists(LOCAL_JAR):
        print(f"[FAIL] JAR not found: {LOCAL_JAR}")
        return False
    
    jar_size = os.path.getsize(LOCAL_JAR) / 1024 / 1024
    print(f"[OK] JAR file: {jar_size:.2f} MB")
    
    # 连接服务器
    print("\n[1/5] Connecting to server...")
    ssh = paramiko.SSHClient()
    ssh.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    ssh.connect(SERVER, username=USER, password=PASSWORD)
    sftp = ssh.open_sftp()
    print("[OK] Connected")
    
    # 上传 JAR
    print("\n[2/5] Uploading JAR...")
    remote_jar = f"{DEPLOY_DIR}/tecbinai-backend-1.0.0.jar"
    sftp.put(LOCAL_JAR, remote_jar)
    print("[OK] JAR uploaded")
    
    # 配置环境变量（写入 systemd service 文件）
    print("\n[3/5] Configuring RSA private key...")
    
    # 创建 systemd service 文件
    service_content = f'''[Unit]
Description=Tecbinai Backend
After=network.target

[Service]
Type=simple
User=root
WorkingDirectory={DEPLOY_DIR}
Environment="LICENSE_RSA_PRIVATE_KEY={RSA_PRIVATE_KEY}"
ExecStart=/usr/bin/java -jar -Dspring.profiles.active=prod {DEPLOY_DIR}/tecbinai-backend-1.0.0.jar
Restart=always
RestartSec=10

[Install]
WantedBy=multi-user.target
'''
    
    # 写入 service 文件
    stdin, stdout, stderr = ssh.exec_command(f"cat > /etc/systemd/system/tecbinai.service << 'EOF'\n{service_content}\nEOF")
    stdout.read()
    print("[OK] systemd service configured")
    
    # 重新加载 systemd 并重启服务
    print("\n[4/5] Restarting service...")
    commands = [
        "systemctl daemon-reload",
        "systemctl stop tecbinai || true",
        "sleep 2",
        "systemctl start tecbinai",
        "systemctl enable tecbinai"
    ]
    
    for cmd in commands:
        stdin, stdout, stderr = ssh.exec_command(cmd)
        stdout.read()
    
    print("[OK] Restart commands executed")
    print("     Waiting for service to start...")
    time.sleep(10)
    
    # 检查服务状态
    stdin, stdout, stderr = ssh.exec_command("systemctl is-active tecbinai")
    status = stdout.read().decode().strip()
    if status == "active":
        print("[OK] Service status: active")
    else:
        print(f"[WARN] Service status: {status}")
        # 查看日志
        stdin, stdout, stderr = ssh.exec_command("journalctl -u tecbinai -n 50 --no-pager")
        print("Service logs:")
        print(stdout.read().decode())
    
    sftp.close()
    ssh.close()
    
    # 验证 API
    print("\n[5/5] Verifying API...")
    time.sleep(5)
    
    try:
        resp = requests.post(
            "https://www.tecbinai.com/api/api/v1/license/verify",
            json={"key": "test-check", "deviceId": "deploy-check"},
            timeout=10
        )
        data = resp.json()
        
        if "signature" in str(data):
            print("[OK] API response contains signature field")
            print(f"     Response: {data}")
            return True
        else:
            print("[WARN] API response does NOT contain signature field")
            print(f"     Response: {data}")
            return False
            
    except Exception as e:
        print(f"[FAIL] API verification failed: {e}")
        return False

if __name__ == "__main__":
    success = main()
    print("\n" + "=" * 60)
    if success:
        print("SUCCESS! RSA signature feature is now LIVE")
    else:
        print("COMPLETED with warnings, please check")
    print("=" * 60)
