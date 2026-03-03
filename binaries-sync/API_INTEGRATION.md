# ClawdSkillsProxy 二进制下载 API 对接方案

> **版本**: v1.0  
> **日期**: 2026-02-06

---

## 一、API 设计概览

### 基础路径

```
https://{HK_SERVER}/api/binaries/
```

### API 列表

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/binaries/list` | GET | 获取所有工具列表 |
| `/api/binaries/{tool}/info` | GET | 获取工具详情和版本 |
| `/api/binaries/{tool}/download` | GET | 下载二进制文件 |
| `/api/binaries/{tool}/sha256` | GET | 获取 SHA256 校验和 |

---

## 二、API 详细说明

### 2.1 获取工具列表

**请求**

```
GET /api/binaries/list
```

**响应**

```json
{
  "success": true,
  "data": {
    "last_sync": "2026-02-06T10:30:00",
    "tools": [
      {
        "name": "ordercli",
        "version": "0.1.0",
        "description": "Order management CLI tool",
        "platforms": ["darwin-arm64", "darwin-amd64", "linux-amd64", "windows-amd64"]
      },
      {
        "name": "peekaboo",
        "version": "2.0.0",
        "description": "Screen monitoring tool for macOS",
        "platforms": ["darwin-arm64", "darwin-amd64"]
      }
      // ... 其他工具
    ]
  }
}
```

### 2.2 获取工具详情

**请求**

```
GET /api/binaries/{tool}/info
GET /api/binaries/{tool}/info?version=0.1.0  # 指定版本
```

**参数**

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| tool | path | 是 | 工具名称 |
| version | query | 否 | 版本号，默认最新 |

**响应**

```json
{
  "success": true,
  "data": {
    "name": "ordercli",
    "repo": "steipete/ordercli",
    "version": "0.1.0",
    "published_at": "2026-01-15T08:00:00Z",
    "synced_at": "2026-02-06T10:30:00",
    "platforms": {
      "darwin-arm64": {
        "size": 5242880,
        "sha256": "a1b2c3d4e5f6..."
      },
      "darwin-amd64": {
        "size": 5500000,
        "sha256": "b2c3d4e5f6a1..."
      },
      "linux-amd64": {
        "size": 5100000,
        "sha256": "c3d4e5f6a1b2..."
      },
      "windows-amd64": {
        "size": 5800000,
        "sha256": "d4e5f6a1b2c3..."
      }
    },
    "available_versions": ["0.1.0", "0.0.9", "0.0.8"]
  }
}
```

### 2.3 下载二进制文件

**请求**

```
GET /api/binaries/{tool}/download?platform={platform}
GET /api/binaries/{tool}/download?platform={platform}&version={version}
```

**参数**

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| tool | path | 是 | 工具名称 |
| platform | query | 是 | 平台标识，如 `darwin-arm64` |
| version | query | 否 | 版本号，默认最新 |

**平台标识**

| 平台标识 | 说明 |
|----------|------|
| darwin-arm64 | macOS Apple Silicon |
| darwin-amd64 | macOS Intel |
| linux-amd64 | Linux x86_64 |
| windows-amd64 | Windows x64 |

**响应**

- 成功: 返回二进制文件（application/octet-stream）
- 响应头包含:
  - `Content-Disposition: attachment; filename="ordercli"`
  - `X-Tool-Version: 0.1.0`
  - `X-SHA256: a1b2c3d4e5f6...`

**错误响应**

```json
{
  "success": false,
  "error": "Tool not found",
  "code": 404
}
```

### 2.4 获取 SHA256 校验和

**请求**

```
GET /api/binaries/{tool}/sha256?platform={platform}
```

**响应**

```json
{
  "success": true,
  "data": {
    "tool": "ordercli",
    "version": "0.1.0",
    "platform": "darwin-arm64",
    "sha256": "a1b2c3d4e5f6789012345678901234567890123456789012345678901234abcd"
  }
}
```

---

## 三、Spring Boot 实现参考

### 3.1 Controller

```java
@RestController
@RequestMapping("/api/binaries")
public class BinariesController {
    
    @Value("${binaries.storage.path:/data/binaries}")
    private String storagePath;
    
    /**
     * 获取工具列表
     */
    @GetMapping("/list")
    public Result<Map<String, Object>> listTools() {
        Path globalMetadata = Paths.get(storagePath, "global_metadata.json");
        // 读取并返回元数据
        // ...
    }
    
    /**
     * 获取工具详情
     */
    @GetMapping("/{tool}/info")
    public Result<Map<String, Object>> getToolInfo(
        @PathVariable String tool,
        @RequestParam(required = false) String version
    ) {
        Path toolDir = Paths.get(storagePath, tool);
        // 读取 metadata.json 和 version.txt
        // ...
    }
    
    /**
     * 下载二进制文件
     */
    @GetMapping("/{tool}/download")
    public ResponseEntity<Resource> downloadBinary(
        @PathVariable String tool,
        @RequestParam String platform,
        @RequestParam(required = false) String version
    ) {
        // 获取版本（默认最新）
        if (version == null) {
            version = readVersionFile(tool);
        }
        
        // 构建文件路径
        Path binaryPath = Paths.get(storagePath, tool, version, platform);
        
        if (!Files.exists(binaryPath)) {
            throw new NotFoundException("Binary not found");
        }
        
        // 读取 SHA256
        String sha256 = readSha256(binaryPath);
        
        // 返回文件
        Resource resource = new FileSystemResource(binaryPath);
        String filename = tool + (platform.contains("windows") ? ".exe" : "");
        
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, 
                    "attachment; filename=\"" + filename + "\"")
            .header("X-Tool-Version", version)
            .header("X-SHA256", sha256)
            .contentType(MediaType.APPLICATION_OCTET_STREAM)
            .body(resource);
    }
    
    /**
     * 获取 SHA256
     */
    @GetMapping("/{tool}/sha256")
    public Result<Map<String, String>> getSha256(
        @PathVariable String tool,
        @RequestParam String platform,
        @RequestParam(required = false) String version
    ) {
        // ...
    }
}
```

### 3.2 配置文件

```yaml
# application.yml
binaries:
  storage:
    path: /data/binaries
```

---

## 四、客户端调用示例

### 4.1 Shell 脚本

```bash
#!/bin/bash
# 下载工具脚本

MIRROR="https://hk-server.example.com"
TOOL="ordercli"

# 检测平台
OS=$(uname -s | tr '[:upper:]' '[:lower:]')
ARCH=$(uname -m)

case "$ARCH" in
    x86_64) ARCH="amd64" ;;
    arm64|aarch64) ARCH="arm64" ;;
esac

PLATFORM="${OS}-${ARCH}"

# 下载
echo "Downloading ${TOOL} for ${PLATFORM}..."
curl -L -o "${TOOL}" \
    "${MIRROR}/api/binaries/${TOOL}/download?platform=${PLATFORM}"

chmod +x "${TOOL}"
echo "Done! Run ./${TOOL} to use."
```

### 4.2 Python 客户端

```python
import requests
import hashlib
import platform

def download_tool(tool_name: str, mirror: str = "https://hk-server.example.com"):
    """下载工具并验证"""
    
    # 检测平台
    os_name = platform.system().lower()
    arch = platform.machine()
    
    if arch == "x86_64":
        arch = "amd64"
    elif arch in ("arm64", "aarch64"):
        arch = "arm64"
    
    plat = f"{os_name}-{arch}"
    
    # 获取工具信息
    info_url = f"{mirror}/api/binaries/{tool_name}/info"
    info = requests.get(info_url).json()
    
    if not info.get("success"):
        raise Exception(f"Tool not found: {tool_name}")
    
    expected_sha256 = info["data"]["platforms"][plat]["sha256"]
    
    # 下载
    download_url = f"{mirror}/api/binaries/{tool_name}/download?platform={plat}"
    response = requests.get(download_url)
    
    # 验证 SHA256
    actual_sha256 = hashlib.sha256(response.content).hexdigest()
    
    if actual_sha256 != expected_sha256:
        raise Exception(f"SHA256 mismatch! Expected {expected_sha256}, got {actual_sha256}")
    
    # 保存
    filename = tool_name + (".exe" if os_name == "windows" else "")
    with open(filename, "wb") as f:
        f.write(response.content)
    
    # 设置可执行权限
    if os_name != "windows":
        import os
        os.chmod(filename, 0o755)
    
    print(f"Downloaded {filename} (version {info['data']['version']})")
    return filename

# 使用
download_tool("ordercli")
```

---

## 五、目录到 API 的映射关系

```
/data/binaries/
├── global_metadata.json      → GET /api/binaries/list
├── ordercli/
│   ├── version.txt           → 用于确定默认版本
│   ├── metadata.json         → GET /api/binaries/ordercli/info
│   └── 0.1.0/
│       ├── darwin-arm64      → GET /api/binaries/ordercli/download?platform=darwin-arm64
│       ├── darwin-arm64.sha256 → GET /api/binaries/ordercli/sha256?platform=darwin-arm64
│       └── ...
```

---

## 六、错误码

| 错误码 | 说明 |
|--------|------|
| 400 | 参数错误（缺少 platform 等） |
| 404 | 工具/版本/平台不存在 |
| 500 | 服务器内部错误 |

---

## 七、安全考虑

1. **限流**: 建议对下载接口做限流，防止滥用
2. **HTTPS**: 生产环境必须使用 HTTPS
3. **日志**: 记录下载日志，便于追踪
4. **校验**: 客户端应验证 SHA256

---

## 八、后续优化

- [ ] 添加 CDN 加速
- [ ] 支持断点续传
- [ ] 添加下载统计
- [ ] 支持按需编译（可选）
