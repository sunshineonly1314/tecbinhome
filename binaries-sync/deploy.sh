#!/bin/bash
# ============================================================
# 二进制同步服务部署脚本
# 用于在香港服务器上部署同步服务
# 
# 架构：同步脚本 + Nginx 静态托管（无需 API 服务）
# ============================================================

set -e

# 颜色定义
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 配置
INSTALL_DIR="/opt/binaries-sync"
STORAGE_DIR="/data/binaries"
LOG_DIR="/var/log/binaries-sync"
SCRIPT_NAME="sync.py"
CONFIG_NAME="tools_config.json"
NGINX_CONF="nginx-binaries.conf"

# 日志函数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查 root 权限
check_root() {
    if [ "$EUID" -ne 0 ]; then
        log_error "请使用 root 权限运行此脚本"
        log_info "尝试: sudo bash deploy.sh"
        exit 1
    fi
}

# 检查依赖
check_dependencies() {
    log_info "检查依赖..."
    
    # Python3
    if command -v python3 &> /dev/null; then
        PYTHON_VERSION=$(python3 --version)
        log_success "Python3: $PYTHON_VERSION"
    else
        log_error "未找到 Python3，正在安装..."
        apt-get update && apt-get install -y python3 python3-pip
    fi
    
    # curl
    if command -v curl &> /dev/null; then
        log_success "curl: $(curl --version | head -1)"
    else
        log_error "未找到 curl，正在安装..."
        apt-get update && apt-get install -y curl
    fi
}

# 创建目录
create_directories() {
    log_info "创建目录..."
    
    # 创建安装目录
    mkdir -p "$INSTALL_DIR"
    log_success "创建: $INSTALL_DIR"
    
    # 创建存储目录
    mkdir -p "$STORAGE_DIR"
    log_success "创建: $STORAGE_DIR"
    
    # 创建日志目录
    mkdir -p "$LOG_DIR"
    log_success "创建: $LOG_DIR"
    
    # 设置权限
    chmod 755 "$INSTALL_DIR"
    chmod 755 "$STORAGE_DIR"
    chmod 755 "$LOG_DIR"
}

# 复制文件
copy_files() {
    log_info "复制文件..."
    
    SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
    
    # 复制同步脚本
    if [ -f "$SCRIPT_DIR/$SCRIPT_NAME" ]; then
        cp "$SCRIPT_DIR/$SCRIPT_NAME" "$INSTALL_DIR/"
        chmod +x "$INSTALL_DIR/$SCRIPT_NAME"
        log_success "复制: $SCRIPT_NAME"
    else
        log_error "未找到 $SCRIPT_NAME"
        exit 1
    fi
    
    # 复制配置文件
    if [ -f "$SCRIPT_DIR/$CONFIG_NAME" ]; then
        cp "$SCRIPT_DIR/$CONFIG_NAME" "$INSTALL_DIR/"
        log_success "复制: $CONFIG_NAME"
    else
        log_error "未找到 $CONFIG_NAME"
        exit 1
    fi
}

# 配置 Cron 定时任务
setup_cron() {
    log_info "配置定时任务..."
    
    # 创建 cron 任务
    CRON_JOB="0 * * * * /usr/bin/python3 $INSTALL_DIR/$SCRIPT_NAME >> $INSTALL_DIR/sync.log 2>&1"
    
    # 检查是否已存在
    if crontab -l 2>/dev/null | grep -q "$SCRIPT_NAME"; then
        log_warn "定时任务已存在，跳过"
    else
        # 添加 cron 任务
        (crontab -l 2>/dev/null; echo "$CRON_JOB") | crontab -
        log_success "定时任务已添加（每小时执行）"
    fi
    
    # 显示当前 cron 任务
    log_info "当前定时任务:"
    crontab -l | grep "$SCRIPT_NAME" || true
}

# 配置 Nginx
setup_nginx() {
    log_info "配置 Nginx..."
    
    # 检查 Nginx 是否安装
    if ! command -v nginx &> /dev/null; then
        log_warn "Nginx 未安装，正在安装..."
        apt-get update && apt-get install -y nginx
    fi
    
    SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
    
    # 复制 Nginx 配置
    if [ -f "$SCRIPT_DIR/$NGINX_CONF" ]; then
        cp "$SCRIPT_DIR/$NGINX_CONF" /etc/nginx/conf.d/binaries.conf
        log_success "Nginx 配置已复制到 /etc/nginx/conf.d/binaries.conf"
    else
        log_warn "未找到 $NGINX_CONF，跳过 Nginx 配置"
        return
    fi
    
    # 测试配置
    if nginx -t; then
        log_success "Nginx 配置测试通过"
        
        # 重载 Nginx
        systemctl reload nginx
        log_success "Nginx 已重载"
    else
        log_error "Nginx 配置测试失败，请检查配置文件"
    fi
}

# 创建 systemd 服务（可选）
setup_systemd_service() {
    log_info "创建 systemd 服务..."
    
    SERVICE_FILE="/etc/systemd/system/binaries-sync.service"
    
    cat > "$SERVICE_FILE" << EOF
[Unit]
Description=GitHub Release Binaries Sync Service
After=network.target

[Service]
Type=oneshot
ExecStart=/usr/bin/python3 $INSTALL_DIR/$SCRIPT_NAME
WorkingDirectory=$INSTALL_DIR
StandardOutput=append:$INSTALL_DIR/sync.log
StandardError=append:$INSTALL_DIR/sync.log

[Install]
WantedBy=multi-user.target
EOF

    # 创建 timer
    TIMER_FILE="/etc/systemd/system/binaries-sync.timer"
    
    cat > "$TIMER_FILE" << EOF
[Unit]
Description=Run binaries sync hourly

[Timer]
OnCalendar=hourly
Persistent=true

[Install]
WantedBy=timers.target
EOF

    # 重新加载 systemd
    systemctl daemon-reload
    
    # 启用 timer（不启动，让用户决定）
    # systemctl enable binaries-sync.timer
    # systemctl start binaries-sync.timer
    
    log_success "systemd 服务已创建"
    log_info "启用服务: systemctl enable --now binaries-sync.timer"
}

# 运行首次同步
run_initial_sync() {
    log_info "是否立即运行首次同步？"
    read -p "输入 y 确认，其他键跳过: " -n 1 -r
    echo
    
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        log_info "开始同步..."
        cd "$INSTALL_DIR"
        python3 "$SCRIPT_NAME" --verbose
        log_success "首次同步完成"
    else
        log_info "跳过首次同步"
        log_info "手动运行: python3 $INSTALL_DIR/$SCRIPT_NAME"
    fi
}

# 显示状态
show_status() {
    # 获取服务器 IP
    SERVER_IP=$(curl -s ifconfig.me 2>/dev/null || echo "YOUR_SERVER_IP")
    
    echo ""
    echo "============================================================"
    echo "  部署完成！"
    echo "============================================================"
    echo ""
    echo "目录结构:"
    echo "  脚本目录:     $INSTALL_DIR"
    echo "  数据目录:     $STORAGE_DIR"
    echo "  日志目录:     $LOG_DIR"
    echo ""
    echo "下载 URL 格式:"
    echo "  版本查询:     http://$SERVER_IP/{tool}/version.txt"
    echo "  元数据:       http://$SERVER_IP/{tool}/metadata.json"
    echo "  二进制文件:   http://$SERVER_IP/{tool}/{version}/{platform}"
    echo "  SHA256校验:   http://$SERVER_IP/{tool}/{version}/{platform}.sha256"
    echo ""
    echo "示例:"
    echo "  http://$SERVER_IP/ordercli/version.txt"
    echo "  http://$SERVER_IP/ordercli/0.1.0/darwin-arm64"
    echo "  http://$SERVER_IP/ordercli/0.1.0/darwin-arm64.sha256"
    echo ""
    echo "常用命令:"
    echo "  手动同步:      python3 $INSTALL_DIR/$SCRIPT_NAME"
    echo "  查看同步日志:  tail -f $LOG_DIR/sync.log"
    echo "  查看访问日志:  tail -f /var/log/nginx/binaries-access.log"
    echo "  同步单个工具:  python3 $INSTALL_DIR/$SCRIPT_NAME --tool ordercli"
    echo "  干运行:        python3 $INSTALL_DIR/$SCRIPT_NAME --dry-run"
    echo ""
    echo "Nginx 管理:"
    echo "  测试配置:     nginx -t"
    echo "  重载配置:     systemctl reload nginx"
    echo "  查看状态:     systemctl status nginx"
    echo ""
    echo "定时同步 (systemd):"
    echo "  启用:         systemctl enable --now binaries-sync.timer"
    echo "  状态:         systemctl status binaries-sync.timer"
    echo "  手动触发:     systemctl start binaries-sync.service"
    echo ""
}

# 主函数
main() {
    echo ""
    echo "============================================================"
    echo "  GitHub Release 二进制同步服务部署"
    echo "============================================================"
    echo ""
    
    check_root
    check_dependencies
    create_directories
    copy_files
    setup_cron
    setup_systemd_service
    setup_nginx
    run_initial_sync
    show_status
}

# 运行
main "$@"
