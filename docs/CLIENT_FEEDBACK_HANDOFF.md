# 客户端反馈 - 过期Key验证问题

**日期**: 2026-02-04  
**测试人**: 服务端  
**问题级别**: 需要客户端配合验证

---

## 问题描述

测试Key过期功能时发现：**Key在数据库中已过期，但客户端仍可正常使用**

### 测试步骤

1. 服务端生成5分钟后过期的测试Key: `test-exp5m-j5uy`
2. 客户端使用该Key激活成功
3. 5分钟后，服务端心跳检测确认Key已过期
4. 客户端重启后，仍然可以正常使用（未提示过期）

### 服务端数据库状态

```
key_value: test-exp5m-j5uy
status: expired              ← 已被标记为过期
expires_at: 2026-02-04 06:45:18
db_now: 2026-02-04 07:03:46  ← 已过期约18分钟
is_expired_in_db: 1          ← 数据库确认已过期
```

---

## 服务端验证逻辑（已确认正常）

### /verify 接口检查过期逻辑

```java
// LicenseService.java 第123-133行
// 4. 检查过期时间
LocalDateTime now = LocalDateTime.now();
if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(now)) {
    if (!"expired".equals(key.getStatus())) {
        key.setStatus("expired");
        keyMapper.updateById(key);
    }
    LicenseVerifyResponse response = buildExpiredResponse(key);
    addSignature(response);
    return response;  // 返回过期错误
}
```

### 过期响应格式

服务端返回过期时，响应格式如下：

```json
{
  "valid": false,
  "errorCode": 1002,
  "errorMessage": "授权已过期，请续费后继续使用",
  "reminder": {
    "type": "error",
    "title": "授权已过期",
    "message": "您的授权已过期，请续费后继续使用。"
  },
  "signature": "xxx..."
}
```

---

## 需要客户端检查的问题

### 1. 启动时是否调用 /verify 接口？

客户端启动时，应该调用服务端 `/verify` 接口验证授权状态，而不是仅依赖本地缓存。

**预期行为**：
- 启动时调用 `/api/api/v1/license/verify`
- 如果返回 `valid=false` 且 `errorCode=1002`，显示过期提示
- 阻止用户继续使用

**请确认**：客户端启动时是否会发送验证请求？还是完全依赖本地缓存？

### 2. 本地缓存的授权信息是否有过期检查？

如果客户端使用本地缓存，应该检查 `expiresAt` 字段：

```json
{
  "license": {
    "expiresAt": "2026-02-04T06:45:18",  // 过期时间
    "daysRemaining": -1                   // 剩余天数（负数=已过期）
  }
}
```

**预期行为**：
- 本地检查 `expiresAt < now`，如果过期则调用服务端确认
- 或者检查 `daysRemaining < 0`

### 3. 心跳检测是否正常工作？

服务端返回 `nextCheckAfterHours=24`（默认24小时心跳间隔）。

**请确认**：
- 心跳定时器是否正常启动？
- 心跳响应中的过期状态是否被正确处理？

### 4. 网络请求是否被缓存？

检查是否有HTTP缓存导致请求没有真正发送到服务端。

---

## 测试建议

### 方案1：抓包验证

使用 Fiddler/Charles 抓包，确认：
1. 客户端启动时是否发送了 `/verify` 请求
2. 服务端响应是什么（应该是 `valid=false, errorCode=1002`）
3. 客户端是否正确处理了响应

### 方案2：使用新的过期Key测试

服务端可以再生成一个过期Key供测试：

```
# 已过期的测试Key（可直接使用）
Key: test-exp5m-j5uy
状态: expired
```

或者通知服务端生成新的测试Key。

### 方案3：日志排查

客户端添加日志，打印：
1. 启动时的验证请求和响应
2. 本地缓存的授权信息
3. 过期检查的判断逻辑

---

## 预期正确行为

当Key过期后，客户端应该：

1. **启动时**：调用 `/verify`，收到过期响应，显示过期提示，阻止使用
2. **运行中**：心跳检测发现过期，显示过期提示，阻止使用
3. **本地检查**：即使离线，也应根据本地 `expiresAt` 判断是否过期

---

## 联系方式

如需服务端配合：
- 生成新的测试Key
- 调整心跳间隔（从24小时改为1分钟）
- 查看服务端日志确认请求是否到达

请反馈测试结果，谢谢！
