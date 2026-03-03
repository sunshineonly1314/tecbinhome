# Clawdbot 客户端对接指南 v2.0

> 更新时间: 2026-01-31  
> 版本: v2.0（增加设备绑定、请求签名、强制更新等功能）

---

## 目录

1. [业务场景说明](#一业务场景说明)
2. [API 概览](#二api-概览)
3. [接口详情](#三接口详情)
4. [数据结构说明](#四数据结构说明)
5. [请求签名机制](#五请求签名机制)
6. [设备绑定机制](#六设备绑定机制)
7. [客户端实现指南](#七客户端实现指南)
8. [错误处理](#八错误处理)
9. [测试清单](#九测试清单)
10. [FAQ](#十faq)

---

## 一、业务场景说明

### 1.1 产品背景

Clawdbot 是一个**本地安装的客户端软件**，用户购买授权码（License Key）后激活使用。

### 1.2 核心需求

| 需求 | 说明 |
|-----|------|
| **授权验证** | 客户端启动时验证授权码是否有效 |
| **设备绑定** | 一个授权码最多绑定 2 台设备 |
| **到期提醒** | 即将到期时弹窗提醒用户续费 |
| **通知推送** | 新功能上线、公告等信息推送 |
| **强制更新** | 版本过低时强制用户更新 |
| **防篡改** | 请求签名防止伪造和重放 |

### 1.3 授权码格式与规则

```
格式: {type}-{timestamp}-{random8}

类型:
- test-xxx   测试版（7天有效期）
- clawd-xxx  基础版（1年有效期）
```

**授权码规则：**

| 前缀 | 类型 | 有效期 | 设备数 | 用途 |
|-----|------|--------|-------|------|
| `test-xxx` | 测试版 | **7 天** | 2 台 | 内测用户、Bug测试 |
| `clawd-xxx` | 基础版 | **365 天（1年）** | 2 台 | 正式付费用户 |

示例: `clawd-1706500000000-a1b2c3d4`

### 1.4 产品等级与功能

| 等级 | tier 值 | 功能特性 |
|-----|---------|---------|
| 基础版 | `basic` | basic_chat, basic_skills, history_7days |

> **注意：** test 和 clawd 开头的授权码**功能完全相同**，都是基础版，只是**有效期不同**。后续会推出高级版本。

---

## 二、API 概览

### 2.1 基础信息

```
Base URL: https://www.tecbinai.com/api/api/v1/license
Content-Type: application/json
```

### 2.2 接口列表

| 接口 | 方法 | 路径 | 说明 |
|-----|------|------|------|
| **验证接口** | POST | `/verify` | 客户端启动时调用（必须） |
| **心跳接口** | POST | `/heartbeat` | 运行期间定时调用（推荐） |
| **设备列表** | GET | `/devices` | 查看已绑定设备 |
| **设备解绑** | POST | `/devices/unbind` | 解绑指定设备 |
| **通知确认** | POST | `/notification/ack` | 上报通知已读 |
| **健康检查** | GET | `/health` | 检查服务状态 |

---

## 三、接口详情

### 3.1 License 验证接口（核心）

**接口**: `POST /api/api/v1/license/verify`

**请求参数**:

```json
{
    "key": "clawd-1706500000000-a1b2c3d4",  // 必填: 授权码
    "deviceId": "a1b2c3d4e5f6g7h8",          // 必填: 设备唯一标识
    "deviceName": "John的电脑",              // 可选: 设备名称
    "appVersion": "1.0.0",                   // 推荐: 客户端版本号
    "osInfo": "Windows 10 Pro 22H2",         // 可选: 操作系统信息
    "shownNotificationIds": [1, 2, 3],       // 可选: 已展示的通知ID
    
    // ===== 签名参数（推荐提供）=====
    "timestamp": 1706500000000,              // 请求时间戳(毫秒)
    "nonce": "random16chars123",             // 随机字符串(16位)
    "sign": "hmac-sha256-signature"          // 请求签名
}
```

**响应示例 - 授权有效**:

```json
{
    "code": 200,
    "message": "success",
    "data": {
        "valid": true,
        "errorCode": null,
        "errorMessage": null,
        "serverTime": 1706500000000,
        "nextCheckAfterHours": 24,
        
        "license": {
            "tier": "basic",
            "tierName": "基础版",
            "expiresAt": "2026-07-31T00:00:00",
            "daysRemaining": 180,
            "keyType": "standard",
            "features": ["basic_chat", "basic_skills", "history_7days"]
        },
        
        "device": {
            "deviceId": "a1b2c3d4e5f6g7h8",
            "deviceLimit": 2,
            "boundDevices": 1,
            "isCurrentBound": true
        },
        
        "notifications": [
            {
                "id": 101,
                "type": "new_feature",
                "title": "🎉 新功能上线",
                "content": "我们推出了全新功能...",
                "displayStyle": "dialog",
                "priority": 10,
                "action": {
                    "text": "了解更多",
                    "url": "https://www.tecbinai.com/features",
                    "type": "url"
                },
                "showOnce": true,
                "validUntil": "2026-03-01T00:00:00"
            }
        ],
        
        "renewalReminder": {
            "show": false,
            "urgency": null,
            "title": null,
            "message": null,
            "renewUrl": null,
            "daysRemaining": 180
        },
        
        "forceUpdate": null
    }
}
```

**响应示例 - 授权无效**:

```json
{
    "code": 200,
    "message": "success",
    "data": {
        "valid": false,
        "errorCode": 1002,
        "errorMessage": "授权已过期，请续费后继续使用",
        "serverTime": 1706500000000,
        
        "license": null,
        "device": null,
        "notifications": null,
        
        "renewalReminder": {
            "show": true,
            "urgency": "critical",
            "title": "授权已过期",
            "message": "您的授权已过期，请续费后继续使用。",
            "renewUrl": "https://www.tecbinai.com/renew?key=clawd-xxx",
            "daysRemaining": 0
        },
        
        "forceUpdate": null
    }
}
```

**响应示例 - 设备超限**:

```json
{
    "code": 200,
    "data": {
        "valid": false,
        "errorCode": 1004,
        "errorMessage": "设备数已达上限(2台)，已绑定: John的电脑, 办公室电脑。请先解绑其他设备。",
        "serverTime": 1706500000000,
        "license": null
    }
}
```

**响应示例 - 需要强制更新**:

```json
{
    "code": 200,
    "data": {
        "valid": true,
        "license": { ... },
        
        "forceUpdate": {
            "required": true,
            "minVersion": "2.0.0",
            "latestVersion": "2.1.0",
            "downloadUrl": "https://www.tecbinai.com/download/clawdbot-windows.exe",
            "updateMessage": "此版本修复了重要安全问题，请立即更新。",
            "blocking": true
        }
    }
}
```

---

### 3.2 心跳接口

**接口**: `POST /api/api/v1/license/heartbeat`

**请求参数**:

```json
{
    "key": "clawd-xxx",
    "deviceId": "device-uuid"
}
```

**响应示例**:

```json
{
    "code": 200,
    "data": {
        "valid": true,
        "daysRemaining": 179,
        "serverTime": 1706500000000
    }
}
```

---

### 3.3 设备列表接口

**接口**: `GET /api/api/v1/license/devices?key=xxx&deviceId=xxx`

**响应示例**:

```json
{
    "code": 200,
    "data": {
        "deviceLimit": 2,
        "boundCount": 2,
        "devices": [
            {
                "deviceId": "a1b2c3d4e5f6g7h8",
                "deviceName": "John的电脑",
                "osInfo": "Windows 10",
                "firstBindAt": "2026-01-15T10:00:00",
                "lastActiveAt": "2026-01-31T08:30:00",
                "isCurrent": true
            },
            {
                "deviceId": "x9y8z7w6v5u4t3s2",
                "deviceName": "办公室电脑",
                "osInfo": "Windows 11",
                "firstBindAt": "2026-01-20T14:00:00",
                "lastActiveAt": "2026-01-30T18:00:00",
                "isCurrent": false
            }
        ]
    }
}
```

---

### 3.4 设备解绑接口

**接口**: `POST /api/api/v1/license/devices/unbind`

**请求参数**:

```json
{
    "key": "clawd-xxx",
    "deviceId": "要解绑的设备ID"
}
```

**响应示例**:

```json
{
    "code": 200,
    "message": "success"
}
```

---

### 3.5 通知确认接口

**接口**: `POST /api/api/v1/license/notification/ack`

**请求参数**:

```json
{
    "key": "clawd-xxx",
    "deviceId": "device-uuid",
    "notificationId": 101,
    "action": "clicked"  // clicked/dismissed/closed
}
```

---

### 3.6 健康检查接口

**接口**: `GET /api/api/v1/license/health`

**响应示例**:

```json
{
    "code": 200,
    "data": {
        "status": "ok",
        "timestamp": 1706500000000,
        "version": "1.0.0"
    }
}
```

---

## 四、数据结构说明

### 4.1 业务错误码

| 错误码 | 常量名 | 说明 | 客户端处理 |
|-------|--------|------|-----------|
| 1001 | ERROR_KEY_NOT_FOUND | 授权码不存在 | 提示检查输入 |
| 1002 | ERROR_KEY_EXPIRED | 授权码已过期 | 显示续费弹窗 |
| 1003 | ERROR_KEY_REVOKED | 授权码已撤销 | 提示联系客服 |
| 1004 | ERROR_DEVICE_LIMIT | 设备数超限 | 显示解绑界面 |
| 1005 | ERROR_KEY_BINDBY_OTHER | 已被他人使用 | 提示联系客服 |
| 1006 | ERROR_INVALID_SIGN | 签名验证失败 | 检查签名算法 |
| 1007 | ERROR_TIMESTAMP_EXPIRED | 时间戳过期 | 检查系统时间 |
| 1008 | ERROR_KEY_EXHAUSTED | 使用次数用尽 | 提示购买新授权 |

### 4.2 通知类型

| type | 说明 | 建议处理 |
|------|------|---------|
| `new_feature` | 新功能上线 | 弹窗展示，引导购买 |
| `announcement` | 公告通知 | 弹窗或横幅展示 |
| `upgrade` | 版本升级提示 | 提示下载新版本 |
| `maintenance` | 维护通知 | 横幅展示 |
| `force_update` | 强制更新 | 阻止使用，强制下载 |

### 4.3 续费提醒紧急程度

| urgency | 触发条件 | UI 建议 |
|---------|---------|---------|
| `info` | 剩余 8-30 天 | 蓝色温和提示 |
| `warning` | 剩余 4-7 天 | 橙色醒目提示 |
| `critical` | 剩余 ≤3 天或已过期 | 红色强调提示 |

---

## 五、请求签名机制

### 5.1 为什么需要签名

- 防止请求被篡改
- 防止重放攻击
- 验证请求来源

### 5.2 签名算法

```
算法: HMAC-SHA256
密钥: 联系管理员获取
格式: key|deviceId|timestamp|nonce
```

### 5.3 Python 实现示例

```python
import hmac
import hashlib
import time
import uuid

# 签名密钥（请向管理员获取）
SIGN_SECRET_KEY = "your_secret_key_here"

def generate_sign(key: str, device_id: str, timestamp: int, nonce: str) -> str:
    """生成请求签名"""
    data = f"{key}|{device_id}|{timestamp}|{nonce}"
    signature = hmac.new(
        SIGN_SECRET_KEY.encode('utf-8'),
        data.encode('utf-8'),
        hashlib.sha256
    ).hexdigest()
    return signature

def build_verify_request(key: str, device_id: str) -> dict:
    """构建带签名的验证请求"""
    timestamp = int(time.time() * 1000)  # 毫秒时间戳
    nonce = uuid.uuid4().hex[:16]        # 16位随机字符串
    sign = generate_sign(key, device_id, timestamp, nonce)
    
    return {
        "key": key,
        "deviceId": device_id,
        "deviceName": get_computer_name(),
        "appVersion": APP_VERSION,
        "osInfo": get_os_info(),
        "timestamp": timestamp,
        "nonce": nonce,
        "sign": sign
    }
```

### 5.4 签名验证规则

1. **时间戳有效期**: 5 分钟（300,000 毫秒）
2. **Nonce 唯一性**: 同一 nonce 不可重复使用
3. **签名不匹配**: 返回错误码 1006

> **注意**: 签名是可选的，不提供签名也可以验证成功。但建议生产环境启用签名以增强安全性。

---

## 六、设备绑定机制

### 6.1 绑定规则

| 规则 | 说明 |
|-----|------|
| 默认设备数 | 2 台 |
| 绑定时机 | 首次验证时自动绑定 |
| 超限处理 | 返回错误码 1004 |
| 解绑方式 | 调用解绑接口 |

### 6.2 设备 ID 生成建议

**推荐方案：硬件指纹 + 本地存储**

```python
import hashlib
import platform
import uuid
import os

def get_device_id() -> str:
    """
    生成设备唯一标识
    
    策略：
    1. 优先使用本地存储的 ID（保证稳定性）
    2. 首次运行时基于硬件信息生成指纹
    """
    device_id_file = os.path.join(get_app_data_dir(), '.device_id')
    
    # 尝试读取已保存的 ID
    if os.path.exists(device_id_file):
        with open(device_id_file, 'r') as f:
            return f.read().strip()
    
    # 首次生成：基于硬件信息
    fingerprint_parts = [
        get_mac_address(),          # 网卡 MAC
        get_machine_id(),           # 系统机器 ID
        platform.node(),            # 主机名
        str(uuid.getnode()),        # UUID 节点
    ]
    
    # 过滤空值并生成哈希
    valid_parts = [p for p in fingerprint_parts if p]
    fingerprint = hashlib.sha256('|'.join(valid_parts).encode()).hexdigest()[:32]
    
    # 保存到本地
    os.makedirs(os.path.dirname(device_id_file), exist_ok=True)
    with open(device_id_file, 'w') as f:
        f.write(fingerprint)
    
    return fingerprint

def get_mac_address() -> str:
    """获取网卡 MAC 地址"""
    try:
        mac = ':'.join(['{:02x}'.format((uuid.getnode() >> i) & 0xff) 
                       for i in range(0, 8*6, 8)][::-1])
        return mac
    except:
        return ""

def get_machine_id() -> str:
    """获取系统机器 ID"""
    try:
        if platform.system() == 'Windows':
            import subprocess
            result = subprocess.check_output(
                'wmic csproduct get uuid', shell=True
            ).decode().split('\n')[1].strip()
            return result
        elif platform.system() == 'Linux':
            with open('/etc/machine-id', 'r') as f:
                return f.read().strip()
        elif platform.system() == 'Darwin':
            import subprocess
            result = subprocess.check_output(
                ['ioreg', '-rd1', '-c', 'IOPlatformExpertDevice']
            ).decode()
            for line in result.split('\n'):
                if 'IOPlatformUUID' in line:
                    return line.split('"')[-2]
        return ""
    except:
        return ""
```

### 6.3 用户换电脑流程

```
用户场景: 从电脑 A 换到电脑 B

1. 在电脑 A 上：
   - 打开软件 → 设置 → 设备管理
   - 或访问: https://www.tecbinai.com/devices?key=xxx
   - 选择当前设备 → 点击「解绑」

2. 在电脑 B 上：
   - 安装软件 → 输入授权码
   - 自动绑定新设备

客户端实现:
- 提供「设备管理」界面
- 显示已绑定设备列表
- 支持一键解绑
```

---

## 七、客户端实现指南

### 7.1 启动流程

```python
def on_app_start():
    """客户端启动入口"""
    
    # 1. 读取本地保存的授权码
    key = load_saved_key()
    if not key:
        show_key_input_dialog()
        return
    
    # 2. 构建并发送验证请求
    try:
        request = build_verify_request(key, get_device_id())
        response = requests.post(
            "https://www.tecbinai.com/api/api/v1/license/verify",
            json=request,
            timeout=10
        ).json()
    except requests.RequestException as e:
        # 网络错误，尝试离线模式
        if can_use_offline():
            start_main_app_offline()
            return
        show_network_error_dialog()
        return
    
    data = response.get('data', {})
    
    # 3. 检查授权状态
    if not data.get('valid'):
        handle_invalid_license(data)
        return
    
    # 4. 保存验证结果（用于离线模式）
    save_verify_result(data)
    
    # 5. 检查强制更新
    force_update = data.get('forceUpdate')
    if force_update and force_update.get('blocking'):
        show_force_update_dialog(force_update)
        return
    
    # 6. 处理续费提醒
    renewal = data.get('renewalReminder')
    if renewal and renewal.get('show'):
        show_renewal_reminder(renewal)
    
    # 7. 处理通知
    notifications = data.get('notifications', [])
    show_notifications(notifications)
    
    # 8. 启动主程序
    start_main_app()
    
    # 9. 启动后台心跳
    start_heartbeat_timer(data.get('nextCheckAfterHours', 24))
```

### 7.2 处理授权无效

```python
def handle_invalid_license(data):
    """处理授权无效的情况"""
    error_code = data.get('errorCode')
    error_message = data.get('errorMessage')
    
    if error_code == 1002:  # 已过期
        renewal = data.get('renewalReminder', {})
        show_expired_dialog(
            message=error_message,
            renew_url=renewal.get('renewUrl')
        )
    
    elif error_code == 1004:  # 设备超限
        show_device_limit_dialog(
            message=error_message,
            on_manage=lambda: open_device_management()
        )
    
    elif error_code == 1007:  # 时间戳过期
        show_error_dialog(
            title="系统时间异常",
            message="请检查您的系统时间是否正确。"
        )
    
    else:
        show_error_dialog(
            title="授权验证失败",
            message=error_message
        )
```

### 7.3 通知展示

```python
def show_notifications(notifications):
    """展示通知列表"""
    # 按优先级排序（已由服务端排序）
    for notif in notifications:
        # 检查本地是否已展示（针对 showOnce）
        if notif.get('showOnce') and has_shown_locally(notif['id']):
            continue
        
        # 检查有效期
        valid_until = notif.get('validUntil')
        if valid_until and datetime.fromisoformat(valid_until) < datetime.now():
            continue
        
        # 展示弹窗
        result = show_notification_dialog(
            title=notif['title'],
            content=notif['content'],
            style=notif.get('displayStyle', 'dialog'),
            action=notif.get('action')
        )
        
        # 记录已展示
        mark_as_shown(notif['id'])
        
        # 上报用户行为
        report_notification_action(notif['id'], result)
```

### 7.4 离线模式

```python
OFFLINE_GRACE_PERIOD_HOURS = 72  # 离线宽限期

def can_use_offline() -> bool:
    """检查是否可以离线使用"""
    cache = load_verify_cache()
    if not cache:
        return False
    
    if not cache.get('valid'):
        return False
    
    # 检查离线时长
    last_verify_time = cache.get('verifyTime')
    hours_offline = (time.time() - last_verify_time) / 3600
    
    if hours_offline > OFFLINE_GRACE_PERIOD_HOURS:
        return False
    
    # 检查授权是否过期
    expires_at = cache.get('expiresAt')
    if expires_at and datetime.fromisoformat(expires_at) < datetime.now():
        return False
    
    return True

def save_verify_result(data):
    """保存验证结果到本地"""
    cache = {
        'valid': data['valid'],
        'verifyTime': time.time(),
        'expiresAt': data['license']['expiresAt'] if data.get('license') else None,
        'tier': data['license']['tier'] if data.get('license') else None,
        'features': data['license']['features'] if data.get('license') else [],
    }
    save_to_local_file('verify_cache.json', cache)
```

### 7.5 心跳定时器

```python
import threading
import time

def start_heartbeat_timer(interval_hours=24):
    """启动心跳定时器"""
    def heartbeat_loop():
        while True:
            time.sleep(interval_hours * 3600)
            try:
                response = send_heartbeat()
                if not response.get('data', {}).get('valid'):
                    # 授权失效，通知用户
                    notify_license_invalid()
            except Exception as e:
                log.warning(f"心跳失败: {e}")
    
    thread = threading.Thread(target=heartbeat_loop, daemon=True)
    thread.start()

def send_heartbeat():
    """发送心跳请求"""
    return requests.post(
        "https://www.tecbinai.com/api/api/v1/license/heartbeat",
        json={
            "key": load_saved_key(),
            "deviceId": get_device_id()
        },
        timeout=10
    ).json()
```

---

## 八、错误处理

### 8.1 HTTP 错误码

| 状态码 | 说明 | 处理方式 |
|-------|------|---------|
| 200 | 成功 | 解析 response.data |
| 400 | 请求参数错误 | 检查请求参数 |
| 403 | 无权限 | 检查 Admin Key |
| 429 | 请求过于频繁 | 等待后重试 |
| 500 | 服务器错误 | 重试或离线模式 |

### 8.2 限流策略

| 接口 | 限制 | 说明 |
|-----|------|------|
| /verify | 60次/分钟/IP | 正常使用不会触发 |
| /heartbeat | 10次/分钟/IP | 心跳间隔建议 ≥1小时 |
| 其他 | 120次/分钟/IP | - |

### 8.3 网络错误重试

```python
def verify_with_retry(key, max_retries=3):
    """带重试的验证"""
    for i in range(max_retries):
        try:
            return verify_license(key)
        except requests.Timeout:
            if i < max_retries - 1:
                time.sleep(2 ** i)  # 指数退避: 1s, 2s, 4s
                continue
            raise
        except requests.ConnectionError:
            if can_use_offline():
                return get_cached_verify_result()
            raise
```

---

## 九、测试清单

### 9.1 功能测试

- [ ] 正常授权码验证成功
- [ ] 无效授权码提示正确
- [ ] 过期授权码展示续费弹窗
- [ ] 设备超限提示正确并显示已绑定设备
- [ ] 设备解绑功能正常
- [ ] 通知弹窗正常显示
- [ ] 通知按钮点击打开链接
- [ ] showOnce 通知不重复显示
- [ ] 续费提醒在正确时机展示
- [ ] 强制更新阻止使用
- [ ] 离线模式正常工作（72小时内）
- [ ] 签名验证正常

### 9.2 异常测试

- [ ] 网络超时处理
- [ ] 服务器 500 错误处理
- [ ] 无网络情况处理
- [ ] 系统时间异常处理
- [ ] 签名错误处理

---

## 十、FAQ

### Q1: 一个授权码可以绑定多少设备？

**A**: 默认 2 台设备。超限时需要先解绑其他设备才能在新设备上使用。

### Q2: 用户换电脑怎么办？

**A**: 用户可以在旧电脑上解绑设备，或者通过软件内的「设备管理」界面远程解绑。

### Q3: 签名是必须的吗？

**A**: 不是必须的，但强烈建议在生产环境启用，以防止请求被篡改或重放。

### Q4: 离线可以使用多久？

**A**: 离线宽限期为 72 小时。超过后需要联网验证才能继续使用。

### Q5: 如何获取签名密钥？

**A**: 请联系管理员获取签名密钥。密钥需要内置在客户端中，请注意代码保护。

### Q6: test 开头和 clawd 开头的授权码有什么区别？

**A**: 目前功能相同，都是基础版本。test 开头用于内测阶段，clawd 开头用于正式销售。

---

## 更新日志

| 版本 | 日期 | 更新内容 |
|-----|------|---------|
| v2.0 | 2026-01-31 | 增加设备绑定、请求签名、强制更新、业务错误码 |
| v1.0 | 2026-01-31 | 初始版本 |

---

## 联系方式

- 技术支持：[联系管理员]
- API 状态：`GET /api/api/v1/license/health`
