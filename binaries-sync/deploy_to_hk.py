#!/usr/bin/env python3
"""
Deploy binaries-sync to HK server
"""

import os
import sys
import time
import paramiko
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from server_config import SERVER_HOST, SERVER_PASSWORD

# Server config
SERVER = SERVER_HOST
PORT = 22
USERNAME = "root"
PASSWORD = SERVER_PASSWORD

# Path config
LOCAL_DIR = Path(__file__).parent
REMOTE_DIR = "/tmp/binaries-sync"
INSTALL_DIR = "/opt/binaries-sync"
DATA_DIR = "/data/binaries"

# Files to upload
FILES_TO_UPLOAD = [
    "sync.py",
    "tools_config.json",
    "deploy.sh",
    "nginx-binaries.conf",
    "check_release_formats.sh",
    "README.md",
]

def connect():
    """Connect to server"""
    print(f"[*] Connecting to {SERVER}...")
    client = paramiko.SSHClient()
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    client.connect(SERVER, port=PORT, username=USERNAME, password=PASSWORD, timeout=30)
    print("[OK] Connected")
    return client

def exec_command(client, cmd, show_output=True):
    """Execute command"""
    print(f">>> {cmd}")
    stdin, stdout, stderr = client.exec_command(cmd)
    exit_code = stdout.channel.recv_exit_status()
    output = stdout.read().decode().strip()
    error = stderr.read().decode().strip()
    
    if show_output and output:
        print(output)
    if error:
        print(f"[WARN] {error}")
    
    return exit_code, output, error

def upload_files(client):
    """Upload files"""
    print("\n[*] Uploading files...")
    sftp = client.open_sftp()
    
    # Create remote dir
    try:
        sftp.mkdir(REMOTE_DIR)
    except:
        pass
    
    # Upload files
    for filename in FILES_TO_UPLOAD:
        local_path = LOCAL_DIR / filename
        remote_path = f"{REMOTE_DIR}/{filename}"
        
        if local_path.exists():
            print(f"  Upload: {filename}")
            sftp.put(str(local_path), remote_path)
        else:
            print(f"  [WARN] Skip (not found): {filename}")
    
    sftp.close()
    print("[OK] Files uploaded")

def run_deploy(client):
    """Run deployment"""
    print("\n[*] Starting deployment...")
    
    commands = [
        # Create directories
        f"mkdir -p {INSTALL_DIR}",
        f"mkdir -p {DATA_DIR}",
        f"mkdir -p /var/log/binaries-sync",
        
        # Copy files
        f"cp {REMOTE_DIR}/*.py {INSTALL_DIR}/",
        f"cp {REMOTE_DIR}/*.json {INSTALL_DIR}/",
        f"cp {REMOTE_DIR}/*.sh {INSTALL_DIR}/",
        f"cp {REMOTE_DIR}/*.md {INSTALL_DIR}/ 2>/dev/null || true",
        
        # Fix line endings
        f"sed -i 's/\\r$//' {INSTALL_DIR}/*.sh",
        f"sed -i 's/\\r$//' {INSTALL_DIR}/*.py",
        
        # Set permissions
        f"chmod +x {INSTALL_DIR}/*.sh",
        f"chmod +x {INSTALL_DIR}/*.py",
    ]
    
    for cmd in commands:
        exec_command(client, cmd, show_output=False)
    
    print("[OK] Files deployed")

def setup_nginx(client):
    """Setup Nginx"""
    print("\n[*] Setting up Nginx...")
    
    # Check Nginx
    exit_code, output, _ = exec_command(client, "nginx -v 2>&1", show_output=False)
    if exit_code != 0:
        print("  Installing Nginx...")
        exec_command(client, "apt-get update && apt-get install -y nginx", show_output=False)
    
    # Copy config
    exec_command(client, f"cp {INSTALL_DIR}/nginx-binaries.conf /etc/nginx/conf.d/binaries.conf")
    
    # Test config
    exit_code, _, _ = exec_command(client, "nginx -t")
    if exit_code == 0:
        exec_command(client, "systemctl reload nginx")
        print("[OK] Nginx configured")
    else:
        print("[WARN] Nginx config has issues, please check manually")

def setup_cron(client):
    """Setup cron job"""
    print("\n[*] Setting up cron job...")
    
    cron_job = f"0 * * * * /usr/bin/python3 {INSTALL_DIR}/sync.py >> /var/log/binaries-sync/sync.log 2>&1"
    
    # Check if exists
    exit_code, output, _ = exec_command(client, "crontab -l 2>/dev/null | grep sync.py", show_output=False)
    
    if "sync.py" in output:
        print("  Cron job already exists, skipping")
    else:
        exec_command(client, f'(crontab -l 2>/dev/null; echo "{cron_job}") | crontab -', show_output=False)
        print("[OK] Cron job added (hourly)")

def check_environment(client):
    """Check environment"""
    print("\n[*] Checking environment...")
    
    # Check Python
    exec_command(client, "python3 --version")
    
    # Check server location
    print("\n[*] Server location:")
    exec_command(client, "curl -s ipinfo.io | grep -E '\"ip\"|\"city\"|\"country\"'")
    
    # Check GitHub connectivity
    print("\n[*] GitHub connectivity:")
    exec_command(client, "curl -s -o /dev/null -w 'HTTP Status: %{http_code}\\n' https://api.github.com")
    
    # Check disk space
    print("\n[*] Disk space:")
    exec_command(client, "df -h / | tail -1")

def run_first_sync(client):
    """Run first sync (dry-run)"""
    print("\n[*] Testing sync (dry-run)...")
    exec_command(client, f"cd {INSTALL_DIR} && python3 sync.py --dry-run --tool ordercli")

def show_summary(client):
    """Show deployment result"""
    # Get server IP
    _, ip, _ = exec_command(client, "curl -s ifconfig.me", show_output=False)
    
    print("\n")
    print("=" * 60)
    print("  Deployment Complete!")
    print("=" * 60)
    print(f"""
Directory structure:
  Scripts: {INSTALL_DIR}
  Data:    {DATA_DIR}
  Logs:    /var/log/binaries-sync/

Download URL format:
  http://{ip}/{{tool}}/version.txt
  http://{ip}/{{tool}}/{{version}}/{{platform}}

Examples:
  http://{ip}/ordercli/version.txt
  http://{ip}/ordercli/0.1.0/darwin-arm64

Next steps:
  1. Run first sync: python3 {INSTALL_DIR}/sync.py
  2. Check Release format: bash {INSTALL_DIR}/check_release_formats.sh
  3. View logs: tail -f /var/log/binaries-sync/sync.log
""")

def main():
    print("=" * 60)
    print("  Binaries Sync - Deploy to HK Server")
    print("=" * 60)
    
    client = None
    try:
        client = connect()
        
        # Check environment
        check_environment(client)
        
        # Upload files
        upload_files(client)
        
        # Deploy
        run_deploy(client)
        
        # Setup Nginx
        setup_nginx(client)
        
        # Setup cron
        setup_cron(client)
        
        # Test sync
        run_first_sync(client)
        
        # Show summary
        show_summary(client)
        
    except Exception as e:
        print(f"\n[ERROR] Deployment failed: {e}")
        import traceback
        traceback.print_exc()
        sys.exit(1)
    finally:
        if client:
            client.close()

if __name__ == "__main__":
    main()
