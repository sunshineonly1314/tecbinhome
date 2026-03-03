#!/bin/bash
# ============================================================
# TecbinAI 服务器安全加固脚本
# 用途：一键加固 SSH、防火墙、fail2ban 等
# 注意：执行前务必确保你有其他方式（如控制台）登录服务器
# 使用：bash 02_server_hardening.sh
# ============================================================

set -e

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

log_info()  { echo -e "${BLUE}[INFO]${NC} $1"; }
log_ok()    { echo -e "${GREEN}[OK]${NC} $1"; }
log_warn()  { echo -e "${YELLOW}[WARN]${NC} $1"; }
log_error() { echo -e "${RED}[ERROR]${NC} $1"; }

# 检查是否以 root 运行
if [ "$(id -u)" != "0" ]; then
    log_error "必须以 root 用户运行此脚本"
    exit 1
fi

echo "============================================"
echo "  TecbinAI 服务器安全加固"
echo "  日期: $(date '+%Y-%m-%d %H:%M:%S')"
echo "============================================"
echo ""
log_warn "此脚本将修改服务器安全配置"
log_warn "确保你有阿里云控制台等备用登录方式"
echo ""
read -p "是否继续？(y/N) " confirm
if [ "$confirm" != "y" ] && [ "$confirm" != "Y" ]; then
    echo "已取消"
    exit 0
fi

# ==================== 1. 创建管理员用户 ====================
echo ""
log_info "========== 1. 创建管理员用户 =========="

NEW_USER="tecadmin"
if id "$NEW_USER" &>/dev/null; then
    log_ok "用户 $NEW_USER 已存在"
else
    read -p "创建管理员用户 $NEW_USER？(y/N) " create_user
    if [ "$create_user" = "y" ] || [ "$create_user" = "Y" ]; then
        adduser --disabled-password --gecos "" "$NEW_USER" 2>/dev/null || useradd -m "$NEW_USER"
        echo "请为 $NEW_USER 设置密码（建议 16 位以上，包含大小写字母、数字、特殊字符）："
        passwd "$NEW_USER"
        usermod -aG sudo "$NEW_USER" 2>/dev/null || usermod -aG wheel "$NEW_USER" 2>/dev/null
        log_ok "用户 $NEW_USER 已创建并加入 sudo 组"
    fi
fi

# ==================== 2. 配置 SSH 密钥认证 ====================
echo ""
log_info "========== 2. 配置 SSH 密钥认证 =========="

if [ -n "$NEW_USER" ] && id "$NEW_USER" &>/dev/null; then
    USER_HOME=$(eval echo "~$NEW_USER")
    SSH_DIR="$USER_HOME/.ssh"

    if [ ! -d "$SSH_DIR" ]; then
        mkdir -p "$SSH_DIR"
        chmod 700 "$SSH_DIR"
        chown "$NEW_USER":"$NEW_USER" "$SSH_DIR"
    fi

    if [ ! -f "$SSH_DIR/authorized_keys" ]; then
        touch "$SSH_DIR/authorized_keys"
        chmod 600 "$SSH_DIR/authorized_keys"
        chown "$NEW_USER":"$NEW_USER" "$SSH_DIR/authorized_keys"
        log_warn "请将你的公钥添加到 $SSH_DIR/authorized_keys"
        log_warn "在本地执行: ssh-copy-id $NEW_USER@$(hostname -I | awk '{print $1}')"
    else
        log_ok "authorized_keys 已存在"
    fi
fi

# ==================== 3. 加固 SSH 配置 ====================
echo ""
log_info "========== 3. 加固 SSH 配置 =========="

SSHD_CONFIG="/etc/ssh/sshd_config"
SSHD_BACKUP="/etc/ssh/sshd_config.bak.$(date +%Y%m%d%H%M%S)"

# 备份
cp "$SSHD_CONFIG" "$SSHD_BACKUP"
log_ok "SSH 配置已备份到: $SSHD_BACKUP"

# 修改 SSH 配置
apply_ssh_setting() {
    local key="$1"
    local value="$2"
    if grep -qE "^#?${key}\s" "$SSHD_CONFIG"; then
        sed -i "s/^#*${key}\s.*/${key} ${value}/" "$SSHD_CONFIG"
    else
        echo "${key} ${value}" >> "$SSHD_CONFIG"
    fi
    log_ok "SSH: ${key} = ${value}"
}

# 改为非标准端口
read -p "SSH 端口（建议 10000-65535 之间，留空保持 22）: " new_port
if [ -n "$new_port" ]; then
    apply_ssh_setting "Port" "$new_port"
else
    new_port=22
fi

# 禁用 root 远程登录（先确认新用户可以 sudo）
read -p "是否禁用 root SSH 登录？确保已配置好 $NEW_USER 用户 (y/N) " disable_root
if [ "$disable_root" = "y" ] || [ "$disable_root" = "Y" ]; then
    apply_ssh_setting "PermitRootLogin" "no"
else
    apply_ssh_setting "PermitRootLogin" "prohibit-password"
    log_warn "Root 登录设为仅允许密钥认证"
fi

# 其他安全设置
apply_ssh_setting "MaxAuthTries" "3"
apply_ssh_setting "LoginGraceTime" "30"
apply_ssh_setting "PermitEmptyPasswords" "no"
apply_ssh_setting "X11Forwarding" "no"
apply_ssh_setting "ClientAliveInterval" "300"
apply_ssh_setting "ClientAliveCountMax" "2"
apply_ssh_setting "AllowTcpForwarding" "no"
apply_ssh_setting "Protocol" "2"

# 暂不禁用密码认证（需先确认密钥已配置）
log_warn "暂未禁用密码认证 - 配置好密钥后执行："
log_warn "  sed -i 's/^PasswordAuthentication.*/PasswordAuthentication no/' $SSHD_CONFIG"
log_warn "  systemctl restart sshd"

# 测试配置
sshd -t 2>/dev/null
if [ $? -eq 0 ]; then
    log_ok "SSH 配置语法检查通过"
    systemctl restart sshd
    log_ok "SSH 服务已重启"
else
    log_error "SSH 配置有误，恢复备份"
    cp "$SSHD_BACKUP" "$SSHD_CONFIG"
    systemctl restart sshd
fi

# ==================== 4. 配置防火墙 (UFW) ====================
echo ""
log_info "========== 4. 配置防火墙 =========="

if ! command -v ufw &>/dev/null; then
    log_info "安装 UFW..."
    apt-get update -qq && apt-get install -y -qq ufw
fi

# 默认策略
ufw default deny incoming
ufw default allow outgoing

# 允许 SSH
ufw allow "$new_port/tcp" comment "SSH"
log_ok "允许 SSH 端口 $new_port"

# 允许 HTTP/HTTPS
ufw allow 80/tcp comment "HTTP"
ufw allow 443/tcp comment "HTTPS"
log_ok "允许 HTTP/HTTPS"

# 允许 MySQL 仅从内部（如果是 253 数据库服务器）
CURRENT_IP=$(hostname -I | awk '{print $1}')
if [ "$CURRENT_IP" = "106.15.198.253" ]; then
    # 253 是数据库服务器，只允许 90 服务器连接 MySQL
    ufw allow from 121.43.61.90 to any port 3310 comment "MySQL from 90 server"
    log_ok "MySQL 3310 端口仅允许 90 服务器访问"

    # 如果还有 8080 端口 Java 后端
    ufw allow from 121.43.61.90 to any port 8080 comment "Java backend from 90 server"
fi

# 启用防火墙
echo ""
read -p "启用 UFW 防火墙？(y/N) " enable_ufw
if [ "$enable_ufw" = "y" ] || [ "$enable_ufw" = "Y" ]; then
    echo "y" | ufw enable
    log_ok "UFW 防火墙已启用"
    ufw status verbose
fi

# ==================== 5. 安装和配置 Fail2ban ====================
echo ""
log_info "========== 5. 配置 Fail2ban =========="

if ! command -v fail2ban-client &>/dev/null; then
    log_info "安装 Fail2ban..."
    apt-get install -y -qq fail2ban
fi

# 创建自定义配置
cat > /etc/fail2ban/jail.local << 'JAILEOF'
[DEFAULT]
bantime = 1800
findtime = 600
maxretry = 5
backend = auto
banaction = ufw

# SSH 防暴力破解
[sshd]
enabled = true
port = ssh
filter = sshd
logpath = /var/log/auth.log
maxretry = 3
findtime = 300
bantime = 3600

# Nginx 429 频率限制
[nginx-429]
enabled = true
port = http,https
filter = nginx-429
logpath = /var/log/nginx/obplugins-proxy.access.log
maxretry = 30
findtime = 60
bantime = 600

# Nginx 认证失败
[nginx-auth-abuse]
enabled = true
port = http,https
filter = nginx-auth-abuse
logpath = /var/log/nginx/obplugins-proxy.access.log
maxretry = 10
findtime = 300
bantime = 1800

# 漏洞扫描器检测
[nginx-scanner]
enabled = true
port = http,https
filter = nginx-scanner
logpath = /var/log/nginx/obplugins-proxy.access.log
maxretry = 5
findtime = 60
bantime = 3600
JAILEOF
log_ok "Fail2ban jail.local 已配置"

# 创建 Nginx 429 过滤器
cat > /etc/fail2ban/filter.d/nginx-429.conf << 'F429EOF'
[Definition]
failregex = ^<HOST> .* "(GET|POST|PUT|DELETE|PATCH) .* HTTP/.*" 429
ignoreregex =
F429EOF

# 创建 Nginx 认证失败过滤器
cat > /etc/fail2ban/filter.d/nginx-auth-abuse.conf << 'FAUTHEOF'
[Definition]
failregex = ^<HOST> .* "(GET|POST) /api/auth/.* HTTP/.*" (401|403)
            ^<HOST> .* "(GET|POST) /api/admin/.* HTTP/.*" (401|403)
ignoreregex =
FAUTHEOF

# 创建扫描器过滤器
cat > /etc/fail2ban/filter.d/nginx-scanner.conf << 'FSCANEOF'
[Definition]
failregex = ^<HOST> .* "(GET|POST) /(wp-admin|\.env|\.git|phpmyadmin|actuator|cgi-bin|\.well-known/security).* HTTP/.*"
ignoreregex =
FSCANEOF

# 更新 SSH jail 端口
if [ "$new_port" != "22" ]; then
    sed -i "s/^port = ssh/port = $new_port/" /etc/fail2ban/jail.local
fi

# 重启 fail2ban
systemctl enable fail2ban
systemctl restart fail2ban
log_ok "Fail2ban 已启动"
fail2ban-client status

# ==================== 6. 系统安全加固 ====================
echo ""
log_info "========== 6. 系统安全加固 =========="

# 限制 cron 访问
if [ ! -f /etc/cron.allow ]; then
    echo "root" > /etc/cron.allow
    log_ok "限制 cron 仅 root 用户可用"
fi

# 设置密码策略
if [ -f /etc/login.defs ]; then
    sed -i 's/^PASS_MAX_DAYS.*/PASS_MAX_DAYS   90/' /etc/login.defs
    sed -i 's/^PASS_MIN_DAYS.*/PASS_MIN_DAYS   1/' /etc/login.defs
    sed -i 's/^PASS_MIN_LEN.*/PASS_MIN_LEN    12/' /etc/login.defs
    log_ok "密码策略已加固（90天过期，最少12位）"
fi

# 内核安全参数
cat >> /etc/sysctl.conf << 'SYSCTLEOF'

# === TecbinAI 安全加固 ===
# 防止 IP 欺骗
net.ipv4.conf.all.rp_filter = 1
net.ipv4.conf.default.rp_filter = 1

# 禁用 ICMP 重定向
net.ipv4.conf.all.accept_redirects = 0
net.ipv4.conf.default.accept_redirects = 0
net.ipv4.conf.all.send_redirects = 0
net.ipv4.conf.default.send_redirects = 0

# 防止 SYN 洪泛
net.ipv4.tcp_syncookies = 1
net.ipv4.tcp_max_syn_backlog = 4096
net.ipv4.tcp_synack_retries = 2

# 忽略 ICMP 广播
net.ipv4.icmp_echo_ignore_broadcasts = 1

# 记录可疑包
net.ipv4.conf.all.log_martians = 1

# 禁用 IPv6（如不需要）
# net.ipv6.conf.all.disable_ipv6 = 1
SYSCTLEOF

sysctl -p &>/dev/null
log_ok "内核安全参数已应用"

# ==================== 7. 自动安全更新 ====================
echo ""
log_info "========== 7. 自动安全更新 =========="

if command -v apt &>/dev/null; then
    if ! dpkg -l | grep -q unattended-upgrades; then
        apt-get install -y -qq unattended-upgrades
    fi

    # 配置仅自动安装安全更新
    cat > /etc/apt/apt.conf.d/50unattended-upgrades << 'UUEOF'
Unattended-Upgrade::Allowed-Origins {
    "${distro_id}:${distro_codename}-security";
};
Unattended-Upgrade::AutoFixInterruptedDpkg "true";
Unattended-Upgrade::Remove-Unused-Dependencies "true";
Unattended-Upgrade::Automatic-Reboot "false";
UUEOF

    cat > /etc/apt/apt.conf.d/20auto-upgrades << 'AUEOF'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
AUEOF

    log_ok "自动安全更新已配置"
fi

# ==================== 完成 ====================
echo ""
echo "============================================"
echo -e "  ${GREEN}服务器安全加固完成！${NC}"
echo "============================================"
echo ""
echo "  后续步骤（手动）:"
echo "  1. 在本地生成 SSH 密钥对: ssh-keygen -t ed25519"
echo "  2. 复制公钥: ssh-copy-id -p $new_port $NEW_USER@$(hostname -I | awk '{print $1}')"
echo "  3. 测试新用户登录成功后，禁用密码认证:"
echo "     sed -i 's/^.*PasswordAuthentication.*/PasswordAuthentication no/' $SSHD_CONFIG"
echo "     systemctl restart sshd"
echo "  4. 更改数据库密码"
echo "  5. 更新应用环境变量中的所有密钥"
echo ""
echo "  配置备份: $SSHD_BACKUP"
echo "============================================"
