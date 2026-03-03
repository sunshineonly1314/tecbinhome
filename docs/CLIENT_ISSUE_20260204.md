# 客户端问题排查 - 授权验证失败

**日期**: 2026-02-04  
**问题 Key**: `clawd-1770088157601-8bda97f4`  
**用户反馈**: 显示 "Error: 授权无效，请先激活或续费"

---

## 1. 服务端排查结果

### 1.1 数据库状态（正常）

| 项目 | 值 |
|------|-----|
| key_value | `clawd-1770088157601-8bda97f4` |
| status | **active** ✅ |
| expires_at | 2027-02-03 11:09:18（还有约1年）✅ |
| device_limit | 2 |
| 已绑定设备 | 1 台 |
| 绑定设备名 | DESKTOP-DBI1D52 |
| 绑定设备ID | 70c3a5ccaecfc39548e541d5d68f109b |
| last_verify_at | 2026-02-04 18:16:02 |

### 1.2 服务端接口测试（正常）

服务端 `/verify` 接口正常工作，能正确返回响应。

---

## 2. 问题分析

用户看到的错误消息 **"授权无效，请先激活或续费"** 不是服务端返回的标准错误消息。

服务端标准错误响应格式如下：

```json
{
  "code": 200,
  "data": {
    "valid": false,
    "errorCode": 1002,
    "errorMessage": "授权已过期，请续费后继续使用"
  }
}
```

**服务端错误码对照：**

| errorCode | errorMessage |
|-----------|--------------|
| 1001 | 授权码不存在，请检查输入是否正确 |
| 1002 | 授权已过期，请续费后继续使用 |
| 1003 | 授权已撤销 |
| 1004 | 设备数已达上限，请先解绑其他设备 |
| 1005 | 该授权码已被其他用户绑定 |
| 1006 | 签名验证失败 |
| 1007 | 时间戳已过期，请检查系统时间 |
| 1008 | 授权次数已用尽 |

用户看到的消息不在上述列表中，推测是**客户端本地生成的错误消息**。

---

## 3. 需要客户端排查的问题

### 3.1 请确认：请求是否成功发送到服务端？

请打印或抓包查看：
- 请求 URL: `https://www.tecbinai.com/api/api/v1/license/verify`
- 请求是否发出？
- HTTP 状态码是多少？
- 响应内容是什么？

### 3.2 请确认：签名算法是否正确？

HMAC 签名算法：

```
算法: HMAC-SHA256
格式: key|deviceId|timestamp|nonce
密钥: Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure
```

示例（TypeScript）：

```typescript
import crypto from 'crypto';

const SECRET_KEY = 'Cb#2026$Tecbinai@Lic3nse!Hmac^Key&Secure';

function generateSign(key: string, deviceId: string, timestamp: number, nonce: string): string {
  const data = `${key}|${deviceId}|${timestamp}|${nonce}`;
  return crypto.createHmac('sha256', SECRET_KEY).update(data).digest('hex');
}
```

### 3.3 请确认：RSA 响应验证是否失败？

如果客户端启用了 RSA 响应验证，验证失败时可能会显示自定义错误消息。

请检查 `rsa-verify.ts` 或类似模块中，验证失败时的错误处理逻辑。

### 3.4 请确认：系统时间是否准确？

服务端有时间戳验证，允许偏差为 **5 分钟**。如果客户端系统时间不准确，会返回 errorCode 1007。

---

## 4. 建议的排查步骤

1. **添加日志**：在发送验证请求前后打印日志
   ```
   [License] 发送验证请求: key=clawd-xxx, deviceId=xxx, timestamp=xxx
   [License] 收到响应: status=200, data={...}
   [License] RSA验证结果: valid=true/false
   ```

2. **抓包确认**：使用 Fiddler/Charles 抓包，确认请求和响应内容

3. **临时禁用 RSA 验证**：如果启用了 RSA 验证，可以临时禁用测试

---

## 5. 联系方式

如需服务端配合：
- 提供测试 Key
- 查看服务端日志
- 调整接口配置

请反馈排查结果，谢谢！
