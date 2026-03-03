#!/bin/bash
# ============================================================
# TecbinAI 服务器安全检查脚本
# 用途：在服务器上运行，检查当前安全状态，不做任何修改
# 使用：scp 到服务器后执行 bash 01_server_security_check.sh
# ============================================================

RED='\033[0;31m'
YELLOW='\033[1;33m'
GREEN='\033[0;32m'
BLUE='\033[0;34m'
NC='\033[0m'

ISSUES=0
WARNINGS=0

pass() { echo -e "  ${GREEN}[PASS]${NC} $1"; }
warn() { echo -e "  ${YELLOW}[WARN]${NC} $1"; WARNINGS=$((WARNINGS+1)); }
fail() { echo -e "  ${RED}[FAIL]${NC} $1"; ISSUES=$((ISSUES+1)); }
info() { echo -e "  ${BLUE}[INFO]${NC} $1"; }
section() { echo -e "\n${BLUE}========== $1 ==========${NC}"; }

echo "============================================"
echo "  TecbinAI 服务器安全检查"
echo "  日期: $(date '+%Y-%m-%d %H:%M:%S')"
echo "  主机: $(hostname)"
echo "  IP:   $(hostname -I 2>/dev/null | awk '{print $1}')"
echo "============================================"

# ==================== 1. SSH 配置检查 ====================
section "1. SSH 配置检查"

SSHD_CONFIG="/etc/ssh/sshd_config"
if [ -f "$SSHD_CONFIG" ]; then
    # 检查 root 登录
    ROOT_LOGIN=$(grep -E "^PermitRootLogin" "$SSHD_CONFIG" | awk '{print $2}')
    if [ "$ROOT_LOGIN" = "no" ] || [ "$ROOT_LOGIN" = "prohibit-password" ]; then
        pass "Root 远程登录已禁用 (PermitRootLogin=$ROOT_LOGIN)"
    elif [ -z "$ROOT_LOGIN" ]; then
        fail "PermitRootLogin 未设置（默认允许 root 登录）"
    else
        fail "Root 远程登录已启用 (PermitRootLogin=$ROOT_LOGIN) - 建议禁用"
    fi

    # 检查密码认证
    PASSWD_AUTH=$(grep -E "^PasswordAuthentication" "$SSHD_CONFIG" | awk '{print $2}')
    if [ "$PASSWD_AUTH" = "no" ]; then
        pass "密码认证已禁用（仅密钥认证）"
    else
        fail "密码认证已启用 - 建议使用密钥认证并禁用密码登录"
    fi

    # 检查 SSH 端口
    SSH_PORT=$(grep -E "^Port" "$SSHD_CONFIG" | awk '{print $2}')
    if [ -z "$SSH_PORT" ] || [ "$SSH_PORT" = "22" ]; then
        warn "SSH 使用默认端口 22 - 建议改为非标准端口"
    else
        pass "SSH 使用非标准端口: $SSH_PORT"
    fi

    # 检查空密码
    PERMIT_EMPTY=$(grep -E "^PermitEmptyPasswords" "$SSHD_CONFIG" | awk '{print $2}')
    if [ "$PERMIT_EMPTY" = "yes" ]; then
        fail "允许空密码登录！"
    else
        pass "空密码登录已禁用"
    fi

    # 检查最大尝试次数
    MAX_AUTH=$(grep -E "^MaxAuthTries" "$SSHD_CONFIG" | awk '{print $2}')
    if [ -z "$MAX_AUTH" ] || [ "$MAX_AUTH" -gt 5 ]; then
        warn "SSH 最大尝试次数未限制或过大 (MaxAuthTries=${MAX_AUTH:-6})"
    else
        pass "SSH 最大尝试次数: $MAX_AUTH"
    fi

    # 检查登录超时
    LOGIN_GRACE=$(grep -E "^LoginGraceTime" "$SSHD_CONFIG" | awk '{print $2}')
    if [ -z "$LOGIN_GRACE" ]; then
        warn "LoginGraceTime 未设置（默认 120 秒）"
    else
        pass "LoginGraceTime: $LOGIN_GRACE"
    fi
else
    fail "SSH 配置文件不存在: $SSHD_CONFIG"
fi

# 检查最近的 SSH 暴力破解尝试
section "1.1 SSH 暴力破解检测"
if [ -f /var/log/auth.log ]; then
    FAILED_SSH=$(grep "Failed password" /var/log/auth.log 2>/dev/null | wc -l)
    if [ "$FAILED_SSH" -gt 100 ]; then
        fail "检测到 $FAILED_SSH 次 SSH 登录失败尝试！可能正在被暴力破解"
        info "最近的攻击源 IP:"
        grep "Failed password" /var/log/auth.log | awk '{print $(NF-3)}' | sort | uniq -c | sort -rn | head -10 | while read count ip; do
            echo "    $count 次 - $ip"
        done
    elif [ "$FAILED_SSH" -gt 10 ]; then
        warn "检测到 $FAILED_SSH 次 SSH 登录失败尝试"
    else
        pass "SSH 登录失败尝试较少 ($FAILED_SSH 次)"
    fi
elif [ -f /var/log/secure ]; then
    FAILED_SSH=$(grep "Failed password" /var/log/secure 2>/dev/null | wc -l)
    if [ "$FAILED_SSH" -gt 100 ]; then
        fail "检测到 $FAILED_SSH 次 SSH 登录失败尝试！"
    else
        pass "SSH 登录失败尝试: $FAILED_SSH 次"
    fi
fi

# 检查当前登录用户
info "当前登录用户:"
who 2>/dev/null | while read line; do
    echo "    $line"
done

# ==================== 2. 防火墙检查 ====================
section "2. 防火墙检查"

# 检查 iptables
if command -v iptables &>/dev/null; then
    RULES=$(iptables -L -n 2>/dev/null | grep -c -E "(ACCEPT|DROP|REJECT)")
    if [ "$RULES" -gt 3 ]; then
        pass "iptables 已配置 ($RULES 条规则)"
    else
        warn "iptables 规则较少 ($RULES 条) - 可能未配置防火墙"
    fi
else
    warn "iptables 未安装"
fi

# 检查 ufw
if command -v ufw &>/dev/null; then
    UFW_STATUS=$(ufw status 2>/dev/null | head -1)
    if echo "$UFW_STATUS" | grep -q "active"; then
        pass "UFW 防火墙已启用"
        info "UFW 规则:"
        ufw status numbered 2>/dev/null | head -20 | while read line; do
            echo "    $line"
        done
    else
        warn "UFW 已安装但未启用"
    fi
else
    info "UFW 未安装（使用 iptables）"
fi

# 检查 firewalld
if command -v firewall-cmd &>/dev/null; then
    if firewall-cmd --state 2>/dev/null | grep -q "running"; then
        pass "firewalld 已启用"
    else
        info "firewalld 已安装但未运行"
    fi
fi

# ==================== 3. 开放端口检查 ====================
section "3. 开放端口检查"

info "当前监听端口:"
if command -v ss &>/dev/null; then
    ss -tlnp 2>/dev/null | grep LISTEN | while read line; do
        echo "    $line"
    done
else
    netstat -tlnp 2>/dev/null | grep LISTEN | while read line; do
        echo "    $line"
    done
fi

# 检查危险端口
DANGEROUS_PORTS="3306 6379 27017 9200 5432 11211 2375"
for port in $DANGEROUS_PORTS; do
    if ss -tlnp 2>/dev/null | grep -q ":$port "; then
        # 检查是否仅监听 localhost
        if ss -tlnp 2>/dev/null | grep ":$port " | grep -q "127.0.0.1\|::1"; then
            pass "端口 $port 仅监听 localhost"
        else
            fail "端口 $port 对外开放！（数据库/缓存端口不应暴露）"
        fi
    fi
done

# ==================== 4. Fail2ban 检查 ====================
section "4. Fail2ban 检查"

if command -v fail2ban-client &>/dev/null; then
    F2B_STATUS=$(fail2ban-client status 2>/dev/null)
    if [ $? -eq 0 ]; then
        pass "Fail2ban 正在运行"
        JAILS=$(fail2ban-client status 2>/dev/null | grep "Jail list" | sed 's/.*://;s/,/ /g')
        info "活跃 Jails: $JAILS"
        for jail in $JAILS; do
            jail=$(echo "$jail" | xargs)
            BANNED=$(fail2ban-client status "$jail" 2>/dev/null | grep "Currently banned" | awk '{print $NF}')
            info "  $jail: 当前封禁 $BANNED 个 IP"
        done
    else
        warn "Fail2ban 已安装但未运行"
    fi
else
    fail "Fail2ban 未安装 - 强烈建议安装"
fi

# ==================== 5. 系统更新检查 ====================
section "5. 系统更新检查"

if command -v apt &>/dev/null; then
    UPDATES=$(apt list --upgradable 2>/dev/null | grep -c "upgradable")
    if [ "$UPDATES" -gt 20 ]; then
        warn "有 $UPDATES 个可用更新 - 建议定期更新系统"
    else
        pass "系统更新状态良好 ($UPDATES 个可用更新)"
    fi

    # 检查安全更新
    SEC_UPDATES=$(apt list --upgradable 2>/dev/null | grep -c "security")
    if [ "$SEC_UPDATES" -gt 0 ]; then
        fail "有 $SEC_UPDATES 个安全更新未安装！"
    fi
elif command -v yum &>/dev/null; then
    UPDATES=$(yum check-update 2>/dev/null | grep -c "updates")
    info "Yum 可用更新: $UPDATES"
fi

# ==================== 6. 用户和权限检查 ====================
section "6. 用户和权限检查"

# 检查 UID=0 的用户（除 root 外）
OTHER_ROOT=$(awk -F: '$3 == 0 && $1 != "root" {print $1}' /etc/passwd)
if [ -n "$OTHER_ROOT" ]; then
    fail "发现 UID=0 的非 root 用户: $OTHER_ROOT"
else
    pass "无异常 UID=0 用户"
fi

# 检查无密码用户
NO_PASSWD=$(awk -F: '($2 == "" || $2 == "!") && $1 != "root" {print $1}' /etc/shadow 2>/dev/null)
if [ -n "$NO_PASSWD" ]; then
    warn "发现无密码账户: $NO_PASSWD"
else
    pass "所有账户均已设密码"
fi

# 检查 sudoers
SUDO_USERS=$(grep -v "^#" /etc/sudoers 2>/dev/null | grep "ALL=(ALL" | awk '{print $1}')
info "拥有 sudo 权限的用户/组: $SUDO_USERS"

# ==================== 7. MySQL 安全检查 ====================
section "7. MySQL/Docker 检查"

# 检查 MySQL 是否运行
if command -v mysql &>/dev/null || command -v docker &>/dev/null; then
    # 检查 Docker MySQL
    if command -v docker &>/dev/null; then
        MYSQL_CONTAINER=$(docker ps 2>/dev/null | grep -i mysql)
        if [ -n "$MYSQL_CONTAINER" ]; then
            info "MySQL 运行在 Docker 中:"
            echo "    $MYSQL_CONTAINER"

            # 检查 MySQL 端口映射
            MYSQL_PORTS=$(docker ps 2>/dev/null | grep mysql | grep -oP '\d+\.\d+\.\d+\.\d+:\d+->\d+')
            if echo "$MYSQL_PORTS" | grep -q "0.0.0.0"; then
                fail "MySQL Docker 端口映射到 0.0.0.0（对所有地址开放）"
            else
                pass "MySQL Docker 端口映射安全"
            fi
        fi
    fi
fi

# ==================== 8. Nginx 检查 ====================
section "8. Nginx 检查"

if command -v nginx &>/dev/null; then
    pass "Nginx 已安装: $(nginx -v 2>&1)"

    # 检查 server_tokens
    if nginx -T 2>/dev/null | grep -q "server_tokens off"; then
        pass "server_tokens 已关闭（不暴露版本）"
    else
        warn "server_tokens 未关闭 - 建议设置 server_tokens off"
    fi

    # 检查 SSL 配置
    if nginx -T 2>/dev/null | grep -q "ssl_protocols"; then
        SSL_PROTOCOLS=$(nginx -T 2>/dev/null | grep "ssl_protocols" | head -1)
        info "SSL 协议: $SSL_PROTOCOLS"
        if echo "$SSL_PROTOCOLS" | grep -q "TLSv1 \|TLSv1;"; then
            fail "仍启用 TLSv1.0 - 存在安全风险"
        fi
        if echo "$SSL_PROTOCOLS" | grep -q "TLSv1.1"; then
            warn "仍启用 TLSv1.1 - 建议仅保留 TLSv1.2 和 TLSv1.3"
        fi
    fi

    # 检查安全 headers
    NGINX_CONFIG=$(nginx -T 2>/dev/null)
    for header in "X-Content-Type-Options" "X-Frame-Options" "X-XSS-Protection" "Strict-Transport-Security"; do
        if echo "$NGINX_CONFIG" | grep -q "$header"; then
            pass "安全 Header 已配置: $header"
        else
            warn "缺少安全 Header: $header"
        fi
    done
else
    warn "Nginx 未安装"
fi

# ==================== 9. 进程和服务检查 ====================
section "9. 可疑进程检查"

# 检查挖矿进程
MINER_PROCS=$(ps aux 2>/dev/null | grep -iE "xmrig|minerd|cpuminer|stratum|cryptonight|kworker.*mine" | grep -v grep)
if [ -n "$MINER_PROCS" ]; then
    fail "发现疑似挖矿进程！"
    echo "$MINER_PROCS" | while read line; do
        echo "    $line"
    done
else
    pass "未发现挖矿进程"
fi

# 检查异常高 CPU 进程
HIGH_CPU=$(ps aux --sort=-%cpu 2>/dev/null | head -6 | tail -5)
info "CPU 占用最高的进程:"
echo "$HIGH_CPU" | while read line; do
    echo "    $line"
done

# ==================== 10. 文件权限检查 ====================
section "10. 敏感文件权限检查"

# 检查 /etc/shadow 权限
SHADOW_PERMS=$(stat -c %a /etc/shadow 2>/dev/null)
if [ "$SHADOW_PERMS" = "640" ] || [ "$SHADOW_PERMS" = "600" ]; then
    pass "/etc/shadow 权限正确: $SHADOW_PERMS"
else
    fail "/etc/shadow 权限过宽: $SHADOW_PERMS（应为 640）"
fi

# 检查 SSH 密钥权限
if [ -d /root/.ssh ]; then
    SSH_DIR_PERMS=$(stat -c %a /root/.ssh 2>/dev/null)
    if [ "$SSH_DIR_PERMS" = "700" ]; then
        pass "/root/.ssh 权限正确: $SSH_DIR_PERMS"
    else
        warn "/root/.ssh 权限: $SSH_DIR_PERMS（应为 700）"
    fi
fi

# 检查世界可写目录
WORLD_WRITABLE=$(find /opt /srv /data -maxdepth 3 -type d -perm -0002 2>/dev/null | head -10)
if [ -n "$WORLD_WRITABLE" ]; then
    warn "发现世界可写目录:"
    echo "$WORLD_WRITABLE" | while read dir; do
        echo "    $dir"
    done
fi

# ==================== 11. 定时任务检查 ====================
section "11. 定时任务检查"

info "Root 用户 crontab:"
crontab -l 2>/dev/null | while read line; do
    echo "    $line"
done

# 检查可疑的 cron 条目
SUSPICIOUS_CRON=$(crontab -l 2>/dev/null | grep -iE "wget|curl|bash -c|python -c|/tmp/|/dev/shm")
if [ -n "$SUSPICIOUS_CRON" ]; then
    warn "发现可疑定时任务:"
    echo "$SUSPICIOUS_CRON" | while read line; do
        echo "    $line"
    done
fi

# ==================== 12. 应用安全检查 ====================
section "12. TecbinAI 应用检查"

# 检查 Java 进程
JAVA_PROC=$(ps aux | grep -E "tecbinai|spring" | grep -v grep)
if [ -n "$JAVA_PROC" ]; then
    pass "TecbinAI 后端正在运行"
    info "$JAVA_PROC" | head -2
else
    info "TecbinAI 后端未在此服务器运行"
fi

# 检查环境变量中是否有敏感信息
if printenv | grep -qi "password\|secret\|token" 2>/dev/null; then
    info "环境变量中包含敏感配置（确保不被日志记录）"
fi

# 检查 .env 文件是否可被 web 访问
if [ -d /root/tecbinai/frontend ]; then
    if [ -f /root/tecbinai/frontend/.env ]; then
        warn "前端目录下存在 .env 文件 - 确保 Nginx 已阻止访问"
    fi
fi

# ==================== 总结 ====================
echo ""
echo "============================================"
echo "  安全检查完成"
echo "============================================"
echo -e "  ${RED}严重问题: $ISSUES${NC}"
echo -e "  ${YELLOW}警告: $WARNINGS${NC}"
echo ""

if [ $ISSUES -gt 0 ]; then
    echo -e "${RED}  请立即修复上述严重问题！${NC}"
    echo "  运行 02_server_hardening.sh 进行自动加固"
fi

echo ""
echo "  报告生成时间: $(date '+%Y-%m-%d %H:%M:%S')"
echo "============================================"
