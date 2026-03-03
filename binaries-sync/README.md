# GitHub Release 二进制文件同步服务

从 GitHub Release 同步 13 个命令行工具的二进制文件，为国内用户提供快速下载。

## 文件说明

| 文件 | 说明 |
|------|------|
| `sync.py` | 主同步脚本 |
| `tools_config.json` | 工具配置文件 |
| `deploy.sh` | 一键部署脚本 |
| `API_INTEGRATION.md` | API 对接文档 |

## 快速部署

### 方式一：一键部署（推荐）

```bash
# 上传文件到服务器后
cd /path/to/binaries-sync
sudo bash deploy.sh
```

### 方式二：手动部署

```bash
# 1. 创建目录
sudo mkdir -p /opt/binaries-sync /data/binaries

# 2. 复制文件
sudo cp sync.py tools_config.json /opt/binaries-sync/

# 3. 测试运行
cd /opt/binaries-sync
python3 sync.py --dry-run

# 4. 首次同步
python3 sync.py

# 5. 配置定时任务
crontab -e
# 添加: 0 * * * * /usr/bin/python3 /opt/binaries-sync/sync.py >> /opt/binaries-sync/sync.log 2>&1
```

## 使用方法

### 同步所有工具

```bash
python3 sync.py
```

### 同步指定工具

```bash
python3 sync.py --tool ordercli
python3 sync.py --tool ordercli --tool peekaboo
```

### 强制重新下载

```bash
python3 sync.py --force
```

### 干运行（不实际下载）

```bash
python3 sync.py --dry-run
```

### 详细输出

```bash
python3 sync.py --verbose
```

## 目录结构

同步完成后，文件存储结构如下：

```
/data/binaries/
├── global_metadata.json      # 全局元数据
├── ordercli/
│   ├── version.txt           # 当前最新版本
│   ├── metadata.json         # 工具元数据
│   └── 0.1.0/                # 版本目录
│       ├── darwin-arm64
│       ├── darwin-arm64.sha256
│       ├── darwin-amd64
│       ├── darwin-amd64.sha256
│       ├── linux-amd64
│       ├── linux-amd64.sha256
│       ├── windows-amd64.exe
│       └── windows-amd64.exe.sha256
├── peekaboo/
│   └── ...
└── ...
```

## 配置说明

`tools_config.json` 主要配置项：

```json
{
  "sync_interval_hours": 1,       // 同步间隔（仅供参考，实际由 cron 控制）
  "max_versions_to_keep": 3,      // 保留的版本数量
  "storage_path": "/data/binaries", // 存储路径
  "tools": [...]                  // 工具列表
}
```

## 环境变量

| 变量 | 说明 | 必填 |
|------|------|------|
| `GITHUB_TOKEN` | GitHub Personal Access Token | 否（但可提高 API 限制） |

设置方法：

```bash
export GITHUB_TOKEN="ghp_xxxxxxxxxxxxx"
```

## 日志

日志文件位置：`/opt/binaries-sync/sync.log`

```bash
# 查看最新日志
tail -f /opt/binaries-sync/sync.log

# 查看最近 100 行
tail -100 /opt/binaries-sync/sync.log
```

## 常见问题

### Q: GitHub API 请求被限流

设置 `GITHUB_TOKEN` 环境变量可将限制从 60 次/小时提升到 5000 次/小时。

### Q: 下载速度慢

确保服务器在香港或其他可以直连 GitHub 的地区。

### Q: 找不到二进制文件

检查 `tools_config.json` 中的 `asset_pattern` 是否与 GitHub Release 中的文件名匹配。

## 工具列表

| 工具 | 仓库 | 平台 |
|------|------|------|
| ordercli | steipete/ordercli | darwin/linux/windows |
| peekaboo | steipete/peekaboo | darwin |
| remindctl | steipete/remindctl | darwin |
| memo | antoniorodr/memo | darwin |
| imsg | steipete/imsg | darwin |
| camsnap | steipete/camsnap | darwin |
| gifgrep | steipete/gifgrep | darwin/linux/windows |
| wacli | steipete/wacli | darwin/linux/windows |
| sag | steipete/sag | darwin |
| songsee | steipete/songsee | darwin |
| gog | steipete/gogcli | darwin/linux/windows |
| spogo | steipete/spogo | darwin/linux |
| summarize | steipete/summarize | darwin/linux |
