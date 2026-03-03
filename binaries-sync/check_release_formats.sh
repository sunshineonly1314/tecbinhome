#!/bin/bash
# ============================================================
# 检查 GitHub Release 文件名格式
# 用于确认 tools_config.json 中的 assetPattern 是否正确
# ============================================================

set -e

# 颜色
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

# GitHub Token（可选，提高 API 限制）
GITHUB_TOKEN="${GITHUB_TOKEN:-}"

# 工具列表
declare -A TOOLS=(
    ["ordercli"]="steipete/ordercli"
    ["peekaboo"]="steipete/peekaboo"
    ["remindctl"]="steipete/remindctl"
    ["memo"]="antoniorodr/memo"
    ["imsg"]="steipete/imsg"
    ["camsnap"]="steipete/camsnap"
    ["gifgrep"]="steipete/gifgrep"
    ["wacli"]="steipete/wacli"
    ["sag"]="steipete/sag"
    ["songsee"]="steipete/songsee"
    ["gog"]="steipete/gogcli"
    ["spogo"]="steipete/spogo"
    ["summarize"]="steipete/summarize"
)

# API 请求函数
github_api() {
    local url="$1"
    local headers=(-H "Accept: application/vnd.github.v3+json")
    
    if [ -n "$GITHUB_TOKEN" ]; then
        headers+=(-H "Authorization: token $GITHUB_TOKEN")
    fi
    
    curl -s "${headers[@]}" "$url"
}

# 主函数
echo "============================================================"
echo "  GitHub Release 文件名格式检查"
echo "============================================================"
echo ""

# 检查 API 限制
echo -e "${BLUE}[INFO]${NC} 检查 GitHub API 状态..."
RATE_LIMIT=$(github_api "https://api.github.com/rate_limit" | grep -o '"remaining":[0-9]*' | head -1 | cut -d: -f2)
echo -e "${BLUE}[INFO]${NC} API 剩余请求次数: $RATE_LIMIT"
echo ""

if [ "$RATE_LIMIT" -lt 20 ]; then
    echo -e "${YELLOW}[WARN]${NC} API 请求次数不足，建议设置 GITHUB_TOKEN"
    echo "  export GITHUB_TOKEN='ghp_xxxx'"
    echo ""
fi

# 输出 JSON 格式头部
echo "// ============================================================"
echo "// 以下是各工具的实际 Release 文件名"
echo "// 请根据此信息更新 tools_config.json 中的 assetPattern"
echo "// ============================================================"
echo ""

# 遍历工具
for tool in "${!TOOLS[@]}"; do
    repo="${TOOLS[$tool]}"
    
    echo "============================================================"
    echo -e "${GREEN}工具: $tool${NC}"
    echo "仓库: https://github.com/$repo"
    echo "------------------------------------------------------------"
    
    # 获取最新 Release
    RELEASE=$(github_api "https://api.github.com/repos/$repo/releases/latest" 2>/dev/null)
    
    if [ -z "$RELEASE" ] || echo "$RELEASE" | grep -q '"message"'; then
        echo -e "${YELLOW}[WARN]${NC} 无法获取 Release 信息（可能没有 Release）"
        echo ""
        continue
    fi
    
    # 提取版本号
    VERSION=$(echo "$RELEASE" | grep -o '"tag_name":"[^"]*"' | cut -d'"' -f4)
    echo "版本: $VERSION"
    echo ""
    
    # 提取 assets
    echo "Assets 文件列表:"
    echo "$RELEASE" | grep -o '"name":"[^"]*"' | cut -d'"' -f4 | while read -r asset; do
        # 分类显示
        if echo "$asset" | grep -qi "darwin\|macos\|mac\|apple"; then
            echo -e "  ${GREEN}[macOS]${NC}   $asset"
        elif echo "$asset" | grep -qi "linux"; then
            echo -e "  ${BLUE}[Linux]${NC}   $asset"
        elif echo "$asset" | grep -qi "windows\|win"; then
            echo -e "  ${YELLOW}[Windows]${NC} $asset"
        else
            echo "  [Other]   $asset"
        fi
    done
    
    echo ""
    
    # 建议的 assetPattern
    echo "建议配置 (tools_config.json):"
    echo "{"
    echo "  \"name\": \"$tool\","
    echo "  \"repo\": \"$repo\","
    echo "  \"platforms\": ["
    
    # 尝试匹配常见模式
    ASSETS=$(echo "$RELEASE" | grep -o '"name":"[^"]*"' | cut -d'"' -f4)
    
    # macOS ARM64
    MAC_ARM=$(echo "$ASSETS" | grep -iE "(darwin|macos|mac).*arm64|arm64.*(darwin|macos|mac)" | head -1)
    if [ -n "$MAC_ARM" ]; then
        PATTERN=$(echo "$MAC_ARM" | sed 's/\.tar\.gz$//' | sed 's/\.zip$//' | sed 's/\.tgz$//')
        echo "    { \"os\": \"darwin\", \"arch\": \"arm64\", \"assetPattern\": \"$PATTERN\" },"
    fi
    
    # macOS AMD64
    MAC_AMD=$(echo "$ASSETS" | grep -iE "(darwin|macos|mac).*(amd64|x86_64|x64)|amd64.*(darwin|macos|mac)" | head -1)
    if [ -n "$MAC_AMD" ]; then
        PATTERN=$(echo "$MAC_AMD" | sed 's/\.tar\.gz$//' | sed 's/\.zip$//' | sed 's/\.tgz$//')
        echo "    { \"os\": \"darwin\", \"arch\": \"amd64\", \"assetPattern\": \"$PATTERN\" },"
    fi
    
    # Linux AMD64
    LINUX_AMD=$(echo "$ASSETS" | grep -iE "linux.*(amd64|x86_64|x64)|amd64.*linux" | head -1)
    if [ -n "$LINUX_AMD" ]; then
        PATTERN=$(echo "$LINUX_AMD" | sed 's/\.tar\.gz$//' | sed 's/\.zip$//' | sed 's/\.tgz$//')
        echo "    { \"os\": \"linux\", \"arch\": \"amd64\", \"assetPattern\": \"$PATTERN\" },"
    fi
    
    # Windows AMD64
    WIN_AMD=$(echo "$ASSETS" | grep -iE "windows.*(amd64|x86_64|x64)|amd64.*windows|\.exe" | head -1)
    if [ -n "$WIN_AMD" ]; then
        PATTERN=$(echo "$WIN_AMD" | sed 's/\.zip$//' | sed 's/\.exe$//')
        echo "    { \"os\": \"windows\", \"arch\": \"amd64\", \"assetPattern\": \"$PATTERN\" },"
    fi
    
    echo "  ]"
    echo "}"
    echo ""
    
    # 避免 API 限流
    sleep 1
done

echo "============================================================"
echo "检查完成！"
echo ""
echo "下一步:"
echo "1. 根据上面的输出，更新 tools_config.json 中的 assetPattern"
echo "2. 注意：有些工具可能没有 Release，需要手动确认"
echo "3. 运行同步测试: python3 sync.py --dry-run"
echo "============================================================"
