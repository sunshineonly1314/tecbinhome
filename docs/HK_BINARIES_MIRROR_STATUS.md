# 香港二进制镜像服务 - 运营状态

> **状态**: ✅ 已上线  
> **上线日期**: 2026-02-06  
> **服务器**: 119.28.129.215 (腾讯云香港)

---

## 服务信息

| 项目 | 值 |
|------|-----|
| 下载地址 | `http://119.28.129.215:8888` |
| 同步频率 | 每小时 (cron) |
| 脚本目录 | `/opt/binaries-sync` |
| 数据目录 | `/data/binaries` |
| 日志目录 | `/var/log/binaries-sync` |

---

## 工具支持状态

| # | 工具 | 版本 | 平台 | 状态 |
|---|------|------|------|------|
| 1 | ordercli | v0.1.0 | darwin/linux/windows | ✅ |
| 2 | peekaboo | v3.0.0-beta3 | darwin (universal) | ✅ |
| 3 | remindctl | v0.1.1 | darwin | ✅ |
| 4 | imsg | v0.4.0 | darwin | ✅ |
| 5 | camsnap | v0.2.0 | darwin/linux/windows | ✅ |
| 6 | wacli | v0.2.0 | darwin (universal) | ✅ |
| 7 | sag | v0.2.2 | darwin/linux/windows | ✅ |
| 8 | gog | v0.9.0 | darwin/linux/windows | ✅ |
| 9 | spogo | v0.2.0 | darwin/linux/windows | ✅ |
| 10 | summarize | v0.10.0 | darwin (arm64) | ✅ |
| 11 | gifgrep | - | - | ⚠️ 无 Release |
| 12 | memo | - | - | ⚠️ 配置待调整 |
| 13 | songsee | - | - | ⚠️ 无 Release |

**支持率: 10/13 (77%)**

---

## URL 格式

```
# 版本查询
http://119.28.129.215:8888/{tool}/version.txt

# 元数据
http://119.28.129.215:8888/{tool}/metadata.json

# 二进制下载
http://119.28.129.215:8888/{tool}/{version}/{platform}

# SHA256 校验
http://119.28.129.215:8888/{tool}/{version}/{platform}.sha256
```

### 平台标识

| 标识 | 说明 |
|------|------|
| darwin-arm64 | macOS Apple Silicon |
| darwin-amd64 | macOS Intel |
| darwin-universal | macOS 通用 |
| linux-amd64 | Linux x86_64 |
| linux-arm64 | Linux ARM64 |
| windows-amd64 | Windows x64 |

---

## 客户端集成

Clawdbot 客户端已集成香港镜像服务：

1. **Fallback 机制**: 当 brew 安装失败时，自动尝试香港服务器下载
2. **安装路径**: `~/.clawdbot/tools/{toolName}/`
3. **进度显示**: 支持下载进度条

### 客户端下载逻辑

```
1. 尝试 brew install {tool}
2. 如果失败，检测平台 (darwin-arm64/darwin-amd64/...)
3. 请求 http://119.28.129.215:8888/{tool}/version.txt
4. 下载 http://119.28.129.215:8888/{tool}/{version}/{platform}
5. 验证 SHA256
6. 安装到 ~/.clawdbot/tools/{tool}/
```

---

## 运维命令

```bash
# SSH 到服务器
ssh root@119.28.129.215

# 手动同步所有工具
cd /opt/binaries-sync && python3 sync.py

# 同步单个工具
python3 sync.py --tool ordercli

# 查看同步日志
tail -f /var/log/binaries-sync/sync.log

# 检查 Nginx 状态
systemctl status nginx
nginx -t

# 查看数据目录
ls -la /data/binaries/
```

---

## 后续计划

- [ ] gifgrep/memo/songsee 有 Release 时加入
- [ ] 考虑添加 CDN 加速
- [ ] 监控和报警
