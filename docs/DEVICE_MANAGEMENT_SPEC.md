# 设备管理功能需求规格

> 版本: v2.0
> 日期: 2026-02-04
> 状态: 单设备模式（自动替换）

---

## 1. 功能概述

### 1.1 背景

用户购买的授权码支持 **1 台设备** 使用（单设备模式）。当用户更换设备时：
- 系统会提示确认是否切换到新设备
- 确认后，旧设备自动解绑，新设备自动绑定
- 切换后有 **24 小时冷却期**，期间不能再次切换设备

### 1.2 核心功能

| 功能 | 描述 |
|------|------|
| 单设备绑定 | 一个授权码同时只能在 1 台设备上使用 |
| 设备切换确认 | 新设备登录时弹窗确认，确认后自动替换旧设备 |
| 切换冷却期 | 切换设备后 24 小时内不能再次切换 |
| 查看当前设备 | 显示当前绑定设备的信息 |

---

## 2. 后端接口规格

### 2.1 验证授权码（/verify）

**接口地址**: `POST /api/api/v1/license/verify`

**请求参数**:

```json
{
  "key": "clawd-xxx-xxx",       // 授权码（必填）
  "deviceId": "device-uuid",    // 设备ID（必填）
  "deviceName": "我的电脑",     // 设备名称
  "deviceFingerprint": "xxx",   // 设备指纹
  "osInfo": "Windows 11 x64",   // 系统信息
  "appVersion": "1.0.0"         // 客户端版本
}
```

**成功响应** (valid=true):

```json
{
  "code": 200,
  "data": {
    "valid": true,
    "license": { "tier": "basic", "daysRemaining": 300 },
    "device": { "deviceLimit": 1, "boundDevices": 1, "isCurrentBound": true }
  }
}
```

**需要确认设备切换** (errorCode=1010):

当新设备登录，且已有其他设备绑定时返回：

```json
{
  "code": 200,
  "data": {
    "valid": false,
    "errorCode": 1010,
    "errorMessage": "检测到已在「我的电脑」上使用此密钥，继续将切换到当前设备",
    "device": {
      "existingDeviceId": "old-device-uuid",
      "existingDeviceName": "我的电脑",
      "existingOsInfo": "Windows 10 x64"
    }
  }
}
```

**设备切换冷却中** (errorCode=1011):

切换后 24 小时内再次切换时返回：

```json
{
  "code": 200,
  "data": {
    "valid": false,
    "errorCode": 1011,
    "errorMessage": "设备切换冷却中，请 20 小时后再试",
    "device": {
      "cooldownRemainingHours": 20,
      "cooldownEndsAt": "2026-02-05T08:00:00"
    }
  }
}
```

---

### 2.2 确认设备切换（/devices/switch）

**接口地址**: `POST /api/api/v1/license/devices/switch`

用户确认切换设备后调用此接口，自动解绑旧设备并绑定新设备。

**请求参数**: 与 /verify 相同

**成功响应**: 与 /verify 成功响应相同

---

### 2.3 获取设备列表（/devices）

**接口地址**: `POST /api/api/v1/license/devices`

**请求参数**:

```json
{
  "key": "clawd-xxx-xxx",       // 授权码（必填）
  "deviceId": "current-device", // 当前设备ID（必填）
  "timestamp": 1700000000000,   // 时间戳毫秒（必填）
  "nonce": "abc123def456ghij",  // 16位随机字符串（必填）
  "sign": "hmac-sha256-sign"    // HMAC-SHA256签名（必填）
}
```

**成功响应**:

```json
{
  "code": 200,
  "data": {
    "deviceLimit": 1,        // 最大设备数（单设备模式）
    "boundCount": 1,         // 已绑定数量
    "devices": [
      {
        "deviceId": "abc123...",
        "deviceName": "我的电脑",
        "osInfo": "Windows 11 x64",
        "firstBindAt": "2026-01-15T10:30:00",
        "lastActiveAt": "2026-02-04T08:15:00",
        "isCurrent": true
      }
    ]
  }
}
```

---

### 2.4 错误码说明

| 错误码 | 含义 | 用户提示 |
|--------|------|----------|
| 1001 | 授权码不存在 | 授权码无效，请检查输入 |
| 1002 | 授权已过期 | 授权已过期，请续费 |
| 1003 | 授权已撤销 | 授权已被撤销，请联系客服 |
| 1006 | 签名验证失败 | 请求验证失败，请重试 |
| 1009 | 解绑冷却中 | 解绑操作需间隔 24 小时，请稍后再试 |
| **1010** | **需要确认设备切换** | **检测到已在其他设备使用，是否切换？** |
| **1011** | **设备切换冷却中** | **设备切换需间隔 24 小时，请稍后再试** |

---

## 3. 客户端 UI 需求（单设备模式）

### 3.1 设备切换确认弹窗

当用户在新设备登录，收到 errorCode=1010 时，显示确认弹窗：

```
┌─────────────────────────────────────────┐
│           确认切换设备？                  │
├─────────────────────────────────────────┤
│                                         │
│  检测到您已在「我的电脑」上使用此密钥     │
│                                         │
│  继续将：                                │
│  • 在当前设备激活此密钥                   │
│  • 「我的电脑」将自动退出登录             │
│                                         │
│  ⚠️ 切换后 24 小时内无法再次切换设备      │
│                                         │
├─────────────────────────────────────────┤
│        [取消]            [确认切换]      │
└─────────────────────────────────────────┘
```

用户点击「确认切换」后，调用 `/devices/switch` 接口完成切换。

### 3.2 设备切换冷却弹窗

当用户在冷却期内（errorCode=1011）尝试切换：

```
┌─────────────────────────────────────────┐
│            无法切换设备                   │
├─────────────────────────────────────────┤
│                                         │
│  设备切换需间隔 24 小时                  │
│                                         │
│  距离下次可切换还有：                    │
│            20 小时 15 分                 │
│                                         │
│  预计可切换时间：2026-02-05 08:00        │
│                                         │
├─────────────────────────────────────────┤
│                  [知道了]                │
└─────────────────────────────────────────┘
```

### 3.3 旧设备被踢出提示

当旧设备下次心跳或操作时，会收到验证失败，客户端应显示：

```
┌─────────────────────────────────────────┐
│           已在其他设备登录                │
├─────────────────────────────────────────┤
│                                         │
│  您的账号已在其他设备上登录使用           │
│                                         │
│  如需在此设备使用，请重新输入授权码       │
│                                         │
├─────────────────────────────────────────┤
│                  [重新激活]              │
└─────────────────────────────────────────┘
```

---

## 4. 交互流程（单设备模式）

### 4.1 首次激活（无已绑定设备）

```
新设备调用 POST /verify 接口
    ↓
服务端检查无已绑定设备
    ↓
直接绑定新设备，返回 valid=true
    ↓
客户端保存授权信息，正常使用
```

### 4.2 设备切换流程

```
新设备调用 POST /verify 接口
    ↓
服务端检查已有设备绑定
    ↓
返回 errorCode=1010，附带已绑定设备信息
    ↓
客户端显示「确认切换设备」弹窗
    ↓
用户点击「确认切换」
    ↓
客户端调用 POST /devices/switch 接口
    ↓
服务端解绑旧设备，绑定新设备
    ↓
返回 valid=true，客户端正常使用
```

### 4.3 设备切换冷却期

```
用户在 24 小时内再次切换设备
    ↓
服务端返回 errorCode=1011
    ↓
客户端显示「冷却期」弹窗
    ↓
用户等待冷却期结束后重试
```

### 4.4 旧设备被踢出

```
旧设备发起心跳或任意操作
    ↓
服务端检查设备未绑定
    ↓
返回验证失败（设备未绑定）
    ↓
客户端显示「已在其他设备登录」提示
    ↓
用户可选择重新输入授权码激活
```

---

## 5. 技术要点

### 5.1 签名生成（TypeScript 参考）

```typescript
import crypto from 'crypto';

const SECRET_KEY = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure';

function generateSign(key: string, deviceId: string, timestamp: number, nonce: string): string {
  const data = `${key}|${deviceId}|${timestamp}|${nonce}`;
  return crypto.createHmac('sha256', SECRET_KEY).update(data).digest('hex');
}

function generateNonce(): string {
  return crypto.randomUUID().replace(/-/g, '').substring(0, 16);
}

// 使用示例
const timestamp = Date.now();
const nonce = generateNonce();
const sign = generateSign(licenseKey, deviceId, timestamp, nonce);

const request = {
  key: licenseKey,
  deviceId: deviceId,
  timestamp: timestamp,
  nonce: nonce,
  sign: sign
};
```

### 5.2 错误处理映射（单设备模式）

```typescript
const ERROR_MESSAGES: Record<number, string> = {
  1001: '授权码不存在，请检查输入',
  1002: '授权已过期，请续费',
  1003: '授权已被撤销，请联系客服',
  1006: '请求验证失败，请检查网络后重试',
  1010: '需要确认设备切换',  // 需要弹窗确认
  1011: '设备切换冷却中，请稍后再试',
};

// 处理验证响应
async function handleVerifyResponse(response: LicenseVerifyResponse): Promise<boolean> {
  if (response.valid) {
    return true;  // 验证成功
  }
  
  switch (response.errorCode) {
    case 1010:
      // 需要确认设备切换
      const confirmed = await showDeviceSwitchDialog(response.device);
      if (confirmed) {
        return await confirmDeviceSwitch();
      }
      return false;
      
    case 1011:
      // 设备切换冷却中
      showCooldownDialog(response.device.cooldownRemainingHours, response.device.cooldownEndsAt);
      return false;
      
    default:
      showErrorMessage(response.errorMessage);
      return false;
  }
}
```

### 5.3 设备切换确认实现

```typescript
async function confirmDeviceSwitch(): Promise<boolean> {
  const response = await fetch('/api/api/v1/license/devices/switch', {
    method: 'POST',
    body: JSON.stringify({
      key: licenseKey,
      deviceId: deviceId,
      deviceName: deviceName,
      osInfo: osInfo,
      appVersion: appVersion
    })
  });
  
  const result = await response.json();
  return result.data.valid;
}
```

---

## 6. 注意事项（单设备模式）

### 6.1 安全考虑

1. **设备切换有冷却期**：防止恶意频繁切换，24 小时冷却
2. **设备 ID 脱敏显示**：日志和 UI 中只显示前 8 位
3. **签名验证**：关键接口需要 HMAC-SHA256 签名

### 6.2 用户体验

1. **切换确认弹窗**：必须让用户明确知道切换后旧设备将被踢出
2. **冷却期提示**：显示剩余时间和预计可切换时间
3. **旧设备被踢出提示**：明确告知用户已在其他设备登录

### 6.3 边界情况

| 场景 | 处理方式 |
|------|----------|
| 网络超时 | 显示「网络连接失败，请检查网络后重试」 |
| 首次激活 | 直接绑定，无需确认弹窗 |
| 设备名为空 | 显示设备 ID 前 8 位 + "..." |
| 冷却期内切换 | 显示冷却期剩余时间，拒绝切换 |

---

## 7. 后续优化（可选）

| 功能 | 优先级 | 说明 |
|------|--------|------|
| 购买多设备版 | P2 | 支持付费升级到多设备（2-5台）|
| 设备重命名 | P3 | 允许用户自定义设备名称 |

---

## 附录 A：完整 API 列表

| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/api/v1/license/verify` | POST | 验证授权码并绑定设备 |
| `/api/api/v1/license/devices/switch` | POST | **确认设备切换（新增）** |
| `/api/api/v1/license/devices` | POST | 获取已绑定设备列表 |
| `/api/api/v1/license/heartbeat` | POST | 心跳保活 |
| `/api/api/v1/license/token` | POST | 获取短期令牌 |

---

## 附录 B：现有双设备用户处理

### 受影响用户统计

改为单设备模式后，约 **12 个授权码** 绑定了 2 台设备，会受到影响。

### 处理方案

现有双设备用户（`device_limit=2`）保持不变，只有新创建的授权码默认为单设备。

如果需要强制所有用户改为单设备，需执行数据库迁移：

```sql
-- 将所有授权码改为单设备限制（谨慎执行）
UPDATE verification_keys SET device_limit = 1 WHERE device_limit = 2;
```

**注意**：执行此迁移后，双设备用户下次在第二台设备登录时会触发设备切换确认流程。
