#!/bin/bash
# ============================================================
# TecbinAI 密码和密钥更换脚本
# 用途：生成新的强密码和密钥，指导更换流程
# 注意：此脚本生成密钥，但需要你手动更新到服务器
# ============================================================

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo "============================================"
echo "  TecbinAI 密码/密钥更换指南"
echo "  日期: $(date '+%Y-%m-%d %H:%M:%S')"
echo "============================================"
echo ""

# ==================== 生成新密钥 ====================

echo -e "${BLUE}=== 1. 生成新的安全密钥 ===${NC}"
echo ""

# JWT Secret (64 字节随机)
NEW_JWT_SECRET=$(openssl rand -hex 32)
echo -e "${GREEN}新 JWT_SECRET:${NC}"
echo "  $NEW_JWT_SECRET"
echo ""

# Admin Secret
NEW_ADMIN_SECRET=$(openssl rand -hex 16)
echo -e "${GREEN}新 ADMIN_SECRET:${NC}"
echo "  $NEW_ADMIN_SECRET"
echo ""

# Admin Ops Secret
NEW_OPS_SECRET=$(openssl rand -hex 16)
echo -e "${GREEN}新 ADMIN_OPS_SECRET:${NC}"
echo "  $NEW_OPS_SECRET"
echo ""

# Update Admin Token
NEW_UPDATE_TOKEN=$(openssl rand -hex 20)
echo -e "${GREEN}新 UPDATE_ADMIN_TOKEN:${NC}"
echo "  $NEW_UPDATE_TOKEN"
echo ""

# Capability Cards Token
NEW_CAPCARDS_TOKEN=$(openssl rand -hex 20)
echo -e "${GREEN}新 CAPABILITY_CARDS_ADMIN_TOKEN:${NC}"
echo "  $NEW_CAPCARDS_TOKEN"
echo ""

# Log Report Token
NEW_LOGREPORT_TOKEN=$(openssl rand -hex 20)
echo -e "${GREEN}新 LOG_REPORT_ADMIN_TOKEN:${NC}"
echo "  $NEW_LOGREPORT_TOKEN"
echo ""

# Skills Proxy Token
NEW_SKILLS_TOKEN=$(openssl rand -hex 20)
echo -e "${GREEN}新 SKILLS_PROXY_TOKEN:${NC}"
echo "  $NEW_SKILLS_TOKEN"
echo ""

# LicenseController ADMIN_KEY
NEW_LICENSE_ADMIN_KEY=$(openssl rand -hex 20)
echo -e "${GREEN}新 LICENSE_ADMIN_KEY (LicenseController):${NC}"
echo "  $NEW_LICENSE_ADMIN_KEY"
echo ""

# ==================== 生成系统密码 ====================

echo -e "${BLUE}=== 2. 建议的新系统密码 ===${NC}"
echo ""

# MySQL root 密码
NEW_MYSQL_PASS=$(openssl rand -base64 24 | tr -d '/' | head -c 24)
echo -e "${GREEN}新 MySQL root 密码:${NC}"
echo "  $NEW_MYSQL_PASS"
echo ""

# Linux root 密码
NEW_ROOT_PASS=$(openssl rand -base64 24 | tr -d '/' | head -c 24)
echo -e "${GREEN}新 Linux root 密码:${NC}"
echo "  $NEW_ROOT_PASS"
echo ""

# ==================== 更换步骤 ====================

echo -e "${BLUE}=== 3. 更换步骤（请按顺序执行） ===${NC}"
echo ""

echo -e "${YELLOW}步骤 1: 更换 Linux 用户密码${NC}"
echo "  在两台服务器上分别执行:"
echo "  # 90 服务器 (121.43.61.90)"
echo "  ssh root@121.43.61.90"
echo "  passwd root"
echo ""
echo "  # 253 服务器 (106.15.198.253)"
echo "  ssh root@106.15.198.253"
echo "  passwd root"
echo ""

echo -e "${YELLOW}步骤 2: 更换 MySQL 密码${NC}"
echo "  在 253 服务器上执行:"
echo "  docker exec -it <mysql_container> mysql -u root -p"
echo "  ALTER USER 'root'@'%' IDENTIFIED BY '$NEW_MYSQL_PASS';"
echo "  FLUSH PRIVILEGES;"
echo ""

echo -e "${YELLOW}步骤 3: 更新应用环境变量${NC}"
echo "  编辑 90 服务器上的 systemd service 或启动脚本，添加："
echo ""
echo "  export DB_URL='jdbc:mysql://106.15.198.253:3310/tecbinai?useUnicode=true&characterEncoding=UTF-8&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true'"
echo "  export DB_USERNAME='root'"
echo "  export DB_PASSWORD='$NEW_MYSQL_PASS'"
echo "  export JWT_SECRET='$NEW_JWT_SECRET'"
echo "  export ADMIN_SECRET='$NEW_ADMIN_SECRET'"
echo "  export ADMIN_OPS_SECRET='$NEW_OPS_SECRET'"
echo "  export UPDATE_ADMIN_TOKEN='$NEW_UPDATE_TOKEN'"
echo "  export CAPABILITY_CARDS_ADMIN_TOKEN='$NEW_CAPCARDS_TOKEN'"
echo "  export LOG_REPORT_ADMIN_TOKEN='$NEW_LOGREPORT_TOKEN'"
echo ""

echo -e "${YELLOW}步骤 4: 更新本地 .server-config${NC}"
echo "  更新 d:\\codeknowledge\\tecbinaihome\\.server-config 中的密码"
echo ""

echo -e "${YELLOW}步骤 5: 更新 LicenseController 中的硬编码 ADMIN_KEY${NC}"
echo "  文件: backend/src/main/java/com/tecbinai/controller/LicenseController.java"
echo "  将 private static final String ADMIN_KEY = \"tecbinai_admin_2024\";"
echo "  改为从环境变量读取:"
echo "  @Value(\"\${license.admin-key}\")"
echo "  private String adminKey;"
echo ""

echo -e "${YELLOW}步骤 6: 重启应用${NC}"
echo "  systemctl restart tecbinai"
echo "  # 或者"
echo "  kill \$(pgrep -f tecbinai) && nohup java -jar tecbinai.jar --spring.profiles.active=prod &"
echo ""

echo -e "${YELLOW}步骤 7: 验证${NC}"
echo "  curl https://www.obplugins.cn/api/api/v1/license/health"
echo ""

echo -e "${RED}重要：请安全保存以上密钥，不要提交到 Git！${NC}"
echo ""

# 保存到加密文件
KEYS_FILE="/tmp/tecbinai_new_keys_$(date +%Y%m%d).txt"
cat > "$KEYS_FILE" << EOF
# TecbinAI 新密钥 - 生成于 $(date)
# 请妥善保存后删除此文件

JWT_SECRET=$NEW_JWT_SECRET
ADMIN_SECRET=$NEW_ADMIN_SECRET
ADMIN_OPS_SECRET=$NEW_OPS_SECRET
UPDATE_ADMIN_TOKEN=$NEW_UPDATE_TOKEN
CAPABILITY_CARDS_ADMIN_TOKEN=$NEW_CAPCARDS_TOKEN
LOG_REPORT_ADMIN_TOKEN=$NEW_LOGREPORT_TOKEN
SKILLS_PROXY_TOKEN=$NEW_SKILLS_TOKEN
LICENSE_ADMIN_KEY=$NEW_LICENSE_ADMIN_KEY

MYSQL_ROOT_PASSWORD=$NEW_MYSQL_PASS
LINUX_ROOT_PASSWORD=$NEW_ROOT_PASS
EOF

chmod 600 "$KEYS_FILE"
echo -e "${GREEN}密钥已保存到: $KEYS_FILE${NC}"
echo -e "${RED}使用后请立即删除: rm $KEYS_FILE${NC}"
