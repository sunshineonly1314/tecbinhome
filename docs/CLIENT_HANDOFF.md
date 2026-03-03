# Clawdbot 客户端对接信息

> 发送给客户端开发同学的完整信息

---

## 一、服务器地址

| 环境 | 地址 |
|-----|------|
| **生产环境** | `https://www.tecbinai.com` |
| **API Base URL** | `https://www.tecbinai.com/api/api/v1/license` |

---

## 二、测试授权码

```
授权码: test-1738300800000-c7d8e9f0
类型: 测试版 (test)
有效期: 7天
设备限制: 2台
状态: ✅ 已验证可用
```

**授权码规则说明：**

| 前缀 | 类型 | 有效期 | 设备数 |
|-----|------|--------|-------|
| `test-xxx` | 测试版 | **7 天** | 2 台 |
| `clawd-xxx` | 基础版 | **365 天（1年）** | 2 台 |

> ✅ 此授权码已在生产环境验证通过，可直接使用。

---

## 三、签名密钥（重要，请妥善保管）

```
密钥: Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure
算法: HMAC-SHA256
格式: key|deviceId|timestamp|nonce
```

**签名生成示例 (Python)**:

```python
import hmac
import hashlib
import time
import uuid

SIGN_SECRET_KEY = "Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure"

def generate_sign(key: str, device_id: str, timestamp: int, nonce: str) -> str:
    data = f"{key}|{device_id}|{timestamp}|{nonce}"
    return hmac.new(
        SIGN_SECRET_KEY.encode('utf-8'),
        data.encode('utf-8'),
        hashlib.sha256
    ).hexdigest()

# 使用示例
key = "test-1738300800000-c7d8e9f0"
device_id = "your-device-id-here"
timestamp = int(time.time() * 1000)
nonce = uuid.uuid4().hex[:16]
sign = generate_sign(key, device_id, timestamp, nonce)

print(f"timestamp: {timestamp}")
print(f"nonce: {nonce}")
print(f"sign: {sign}")
```

---

## 四、API 接口速查

### 4.1 验证接口（启动时调用）

```bash
POST https://www.tecbinai.com/api/api/v1/license/verify
Content-Type: application/json

{
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "your-device-id",
    "deviceName": "测试电脑",
    "appVersion": "1.0.0",
    "osInfo": "Windows 10",
    "timestamp": 1738300800000,
    "nonce": "abc123def456ghij",
    "sign": "hmac签名"
}
```

### 4.2 心跳接口（定时调用）

```bash
POST https://www.tecbinai.com/api/api/v1/license/heartbeat
Content-Type: application/json

{
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "your-device-id"
}
```

### 4.3 设备列表

```bash
GET https://www.tecbinai.com/api/api/v1/license/devices?key=test-1738300800000-c7d8e9f0&deviceId=your-device-id
```

### 4.4 解绑设备

```bash
POST https://www.tecbinai.com/api/api/v1/license/devices/unbind
Content-Type: application/json

{
    "key": "test-1738300800000-c7d8e9f0",
    "deviceId": "要解绑的设备ID"
}
```

### 4.5 健康检查

```bash
GET https://www.tecbinai.com/api/api/v1/license/health
```

---

## 五、业务错误码

| 错误码 | 说明 | 处理方式 |
|-------|------|---------|
| 1001 | 授权码不存在 | 提示用户检查输入 |
| 1002 | 授权码已过期 | 显示续费弹窗 |
| 1003 | 授权码已撤销 | 提示联系客服 |
| 1004 | 设备数超限 | 显示设备管理界面 |
| 1005 | 已被他人使用 | 提示联系客服 |
| 1006 | 签名验证失败 | 检查签名算法/密钥 |
| 1007 | 时间戳过期 | 检查系统时间 |
| 1008 | 使用次数用尽 | 提示购买新授权 |

---

## 六、测试要点

### 6.1 基本验证

1. 使用测试授权码调用 `/verify` 接口
2. 检查返回的 `valid=true`
3. 检查 `license.features` 功能列表
4. 检查 `device.boundDevices` 设备绑定数

### 6.2 设备绑定测试

1. 用不同的 `deviceId` 调用 2 次（模拟 2 台设备）
2. 第 3 次应返回错误码 `1004`（设备超限）
3. 调用解绑接口，再次验证应成功

### 6.3 签名测试

1. 不带签名参数 → 应该验证成功（签名可选）
2. 带错误签名 → 应该返回 `1006`
3. 带正确签名 → 应该验证成功

---

## 七、完整文档

详细对接文档请查看：

📄 **CLIENT_INTEGRATION_GUIDE.md** （同目录下）

包含：
- 完整数据结构说明
- Python 代码示例
- 离线模式实现
- 通知系统处理
- 续费提醒展示
- 强制更新处理

---

## 八、联系方式

如有问题请联系后端负责人。

---

**注意事项：**

1. ⚠️ 签名密钥请妥善保管，不要泄露
2. ⚠️ 测试完成后，生产环境需更换正式授权码
3. ⚠️ 签名是可选的，但生产环境建议启用
