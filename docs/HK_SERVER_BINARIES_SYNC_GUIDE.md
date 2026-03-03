# 香港服务器二进制文件同步操作手册

> **面向对象**: 香港 Home 服务器维护人员  
> **创建日期**: 2026-02-06  
> **更新日期**: 2026-02-06  
> **版本**: v1.1（采纳版本分层建议）

---

## 一、背景

我们需要用香港服务器托管 GitHub Release 上的 **13 个命令行工具**的二进制文件，给国内用户提供快速下载。

### 为什么选择香港？

| 优势 | 说明 |
|------|------|
| 🚀 GitHub 直连快 | 香港直连 GitHub 速度快，无需代理 |
| 📡 国内延迟低 | 国内访问香港延迟通常 < 50ms |
| 🌏 网络稳定 | 国际出口带宽充足 |

---

## 二、环境测试（必须先执行）

### 测试脚本

请复制以下脚本到服务器执行：

```bash
#!/bin/bash
# ========================================
# GitHub 连通性与环境测试脚本
# ========================================

echo "========================================"
echo "  香港服务器环境测试"
echo "========================================"
echo ""

echo "=== 1. 测试服务器位置 ==="
curl -s ipinfo.io | grep -E '"ip"|"city"|"region"|"country"'
echo ""

echo "=== 2. 测试 GitHub API ==="
curl -s -o /dev/null -w "HTTP Status: %{http_code}\n" https://api.github.com
echo ""

echo "=== 3. 测试 GitHub Release 下载速度 ==="
echo "下载 ripgrep (约 2MB)..."
time curl -L -o /tmp/test-rg.tar.gz \
  "https://github.com/BurntSushi/ripgrep/releases/download/14.1.0/ripgrep-14.1.0-x86_64-unknown-linux-musl.tar.gz" \
  2>&1 | tail -3
# 清理测试文件
rm -f /tmp/test-rg.tar.gz
echo ""

echo "=== 4. 检查 Python 环境 ==="
python3 --version 2>/dev/null || echo "❌ 未安装 Python3"
pip3 --version 2>/dev/null || echo "❌ 未安装 pip3"
echo ""

echo "=== 5. 检查磁盘空间 ==="
df -h / | tail -1
echo ""

echo "=== 6. 检查现有目录 ==="
ls -la /opt/binaries-sync 2>/dev/null || echo "📁 /opt/binaries-sync 不存在（需要创建）"
ls -la /data/binaries 2>/dev/null || echo "📁 /data/binaries 不存在（需要创建）"
echo ""

echo "========================================"
echo "  测试完成！请将结果发送给开发团队"
echo "========================================"
```

### 测试结果检查清单

请确认以下所有项目：

| 检查项 | 要求 | 状态 |
|--------|------|------|
| 服务器位置 | country: "HK" | ☐ |
| GitHub API | HTTP Status: 200 | ☐ |
| 下载速度 | > 500 KB/s (理想 > 2 MB/s) | ☐ |
| Python3 | 已安装 (3.8+) | ☐ |
| pip3 | 已安装 | ☐ |
| 磁盘空间 | > 5 GB 可用 | ☐ |

---

## 三、架构方案

### 系统架构图

```
┌─────────────────┐     直连     ┌─────────────────────────────┐
│     GitHub      │ ◄──────────► │      香港服务器              │
│  Release 文件   │              │                             │
└─────────────────┘              │  /opt/binaries-sync/        │ ← 同步脚本
                                 │  /data/binaries/            │ ← 二进制存储
                                 │  ClawdSkillsProxy API       │ ← 对外服务
                                 └──────────────┬──────────────┘
                                                │
                                                ▼
                                         ┌──────────────┐
                                         │   用户下载    │
                                         │  (国内用户)   │
                                         └──────────────┘
```

### 工作流程

1. **同步脚本**每小时从 GitHub 拉取最新 Release
2. 解压后存储二进制文件到 `/data/binaries/`
3. **ClawdSkillsProxy** 提供 API 给用户下载

### 目录结构

```
/opt/binaries-sync/           # 同步脚本目录
├── sync.py                   # 主同步脚本
├── tools_config.json         # 工具配置文件
├── sync.log                  # 同步日志
└── .env                      # 环境变量（如有）

/data/binaries/               # 二进制文件存储目录（按版本分层）
├── ordercli/
│   ├── version.txt           # 当前最新版本号（如：0.1.0）
│   ├── metadata.json         # 工具元信息
│   ├── 0.1.0/                # 版本目录
│   │   ├── darwin-arm64              # 二进制文件
│   │   ├── darwin-arm64.sha256       # SHA256 校验和
│   │   ├── darwin-amd64
│   │   ├── darwin-amd64.sha256
│   │   ├── linux-amd64
│   │   ├── linux-amd64.sha256
│   │   ├── windows-amd64.exe
│   │   └── windows-amd64.exe.sha256
│   └── 0.0.9/                # 旧版本（可选保留）
│       └── ...
├── peekaboo/
│   ├── version.txt           # 当前最新版本号
│   ├── metadata.json
│   └── 2.0.0/
│       ├── darwin-arm64
│       ├── darwin-arm64.sha256
│       └── ...
├── ... (其他工具)
└── global_metadata.json      # 全局元数据（所有工具版本汇总）
```

### 版本分层设计的优势

| 优势 | 说明 |
|------|------|
| 🔄 支持回滚 | 保留多个历史版本，出问题可快速切换 |
| 📋 版本查询 | `version.txt` 快速获取最新版本号 |
| ✅ 完整性校验 | `.sha256` 文件确保下载完整性 |
| 🧹 清理方便 | 可按版本目录清理旧版本 |

---

## 四、需要托管的 13 个工具

| # | 工具名 | GitHub 仓库 | 支持平台 | 说明 |
|---|--------|-------------|----------|------|
| 1 | ordercli | [steipete/ordercli](https://github.com/steipete/ordercli) | darwin/linux/windows | 订单管理 CLI |
| 2 | peekaboo | [steipete/peekaboo](https://github.com/steipete/peekaboo) | darwin | 屏幕监控 |
| 3 | remindctl | [steipete/remindctl](https://github.com/steipete/remindctl) | darwin | 提醒事项控制 |
| 4 | memo | [antoniorodr/memo](https://github.com/antoniorodr/memo) | darwin | 备忘录工具 |
| 5 | imsg | [steipete/imsg](https://github.com/steipete/imsg) | darwin | iMessage CLI |
| 6 | camsnap | [steipete/camsnap](https://github.com/steipete/camsnap) | darwin | 摄像头截图 |
| 7 | gifgrep | [steipete/gifgrep](https://github.com/steipete/gifgrep) | darwin/linux/windows | GIF 搜索 |
| 8 | wacli | [steipete/wacli](https://github.com/steipete/wacli) | darwin/linux/windows | WhatsApp CLI |
| 9 | sag | [steipete/sag](https://github.com/steipete/sag) | darwin | 智能代理 |
| 10 | songsee | [steipete/songsee](https://github.com/steipete/songsee) | darwin | 音乐识别 |
| 11 | gog | [steipete/gogcli](https://github.com/steipete/gogcli) | darwin/linux/windows | GOG CLI |
| 12 | spogo | [steipete/spogo](https://github.com/steipete/spogo) | darwin/linux | Spotify CLI |
| 13 | summarize | [steipete/summarize](https://github.com/steipete/summarize) | darwin/linux | 文本摘要 |

### 预估磁盘占用

- **单工具平均**: 5-20 MB
- **总计**: 约 **2-3 GB**（13 个工具 × 多平台 × 多版本）

---

## 五、需要反馈的信息

请维护人员提供以下信息：

### 必需信息

| 项目 | 您的回复 |
|------|----------|
| 服务器公网 IP 或域名 | |
| 操作系统版本 | |
| 测试脚本输出结果 | （附截图或文本） |

### SSH 访问（如需远程协助）

| 项目 | 您的回复 |
|------|----------|
| SSH 端口 | |
| 用户名 | |
| 认证方式（密码/密钥） | |

### ClawdSkillsProxy 状态

| 问题 | 您的回复 |
|------|----------|
| 是否已部署在此服务器？ | ☐ 是 / ☐ 否 |
| 如已部署，API 基础路径是？ | 例: `http://IP:8080/api` |
| 如未部署，是否需要部署？ | ☐ 是 / ☐ 否 |

---

## 六、后续步骤

### 测试通过后，我们将提供：

1. **完整的同步脚本** (`sync.py`)
   - 自动从 GitHub Release 下载
   - 支持增量更新
   - 错误重试机制

2. **配置文件** (`tools_config.json`)
   - 13 个工具的详细配置
   - 平台映射规则
   - 版本检测逻辑

3. **API 接口对接说明**
   - 下载 API 设计
   - 版本查询 API
   - 与 ClawdSkillsProxy 集成方案

4. **Cron 定时任务配置**
   ```bash
   # 每小时同步一次
   0 * * * * /usr/bin/python3 /opt/binaries-sync/sync.py >> /opt/binaries-sync/sync.log 2>&1
   ```

---

## 七、常见问题

### Q1: 如果 Python3 未安装怎么办？

```bash
# Ubuntu/Debian
sudo apt update && sudo apt install -y python3 python3-pip

# CentOS/RHEL
sudo yum install -y python3 python3-pip

# 验证安装
python3 --version
pip3 --version
```

### Q2: 如何创建所需目录？

```bash
# 创建同步脚本目录
sudo mkdir -p /opt/binaries-sync
sudo chown $USER:$USER /opt/binaries-sync

# 创建二进制存储目录
sudo mkdir -p /data/binaries
sudo chown $USER:$USER /data/binaries
```

### Q3: 磁盘空间不足怎么办？

- 检查是否有旧文件可清理
- 考虑挂载额外磁盘到 `/data`
- 只保留最新版本（可配置）

### Q4: GitHub 下载速度慢？

如果下载速度 < 500 KB/s，可能原因：
- 服务器不在香港（检查 ipinfo.io 结果）
- 网络拥堵（尝试不同时段）
- 需要检查防火墙/代理配置

---

## 八、联系方式

如有问题，请联系开发团队：

- **即时通讯**: [填写联系方式]
- **邮箱**: [填写邮箱]

---

**有问题随时问！** 🚀
