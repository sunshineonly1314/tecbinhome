# 服务端 RSA 签名升级文档

## 概述

为增强 License 验证的安全性，需要在服务端响应中增加 RSA 签名。客户端使用公钥验证响应的真实性，防止中间人攻击和响应伪造。

## 技术方案

| 项目 | 决定 |
|------|------|
| 签名算法 | SHA256withRSA |
| 密钥长度 | 2048 位 |
| 私钥存储 | 环境变量 `LICENSE_RSA_PRIVATE_KEY` |
| 签名格式 | 固定字段拼接（避免 JSON 序列化差异） |

## 需要改造的接口

| 接口 | 方法 | 改动 |
|------|------|------|
| `/api/v1/license/verify` | POST | 响应增加 `signature` 字段 |
| `/api/v1/license/heartbeat` | POST | 响应增加 `signature` 字段 |

---

## 第一步：生成 RSA 密钥对

### 方式 1：运行项目内置工具类（推荐）

项目已包含密钥生成工具，直接运行即可：

```bash
# 在 backend 目录下
cd backend

# 编译并运行密钥生成工具
mvn compile exec:java -Dexec.mainClass="com.tecbinai.util.RsaKeyGenerator"

# 或者在 IDE 中直接运行 RsaKeyGenerator.java 的 main 方法
```

运行后会输出：
- **私钥**：配置到环境变量 `LICENSE_RSA_PRIVATE_KEY`
- **公钥**：发送给客户端

### 方式 2：使用 OpenSSL

```bash
# 生成私钥（PKCS#8 格式，Java 友好）
openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048

# 从私钥导出公钥
openssl rsa -pubout -in private_key.pem -out public_key.pem

# 查看私钥内容（用于环境变量）
cat private_key.pem
```

### 私钥格式说明

环境变量中存储的是 **Base64 编码的 PKCS#8 格式私钥**（不含 PEM 头尾）：

```
# 原始 PEM 格式
-----BEGIN PRIVATE KEY-----
MIIEvgIBADANBgkqhkiG9w0BAQEFAASC...
-----END PRIVATE KEY-----

# 环境变量中只保存中间的 Base64 部分（去掉换行）
MIIEvgIBADANBgkqhkiG9w0BAQEFAASC...
```

---

## 第二步：代码已自动添加

以下代码文件已添加到项目中，无需手动创建：

| 文件 | 说明 |
|------|------|
| `util/RsaSignUtil.java` | RSA 签名工具类 |
| `util/RsaKeyGenerator.java` | 密钥对生成工具 |

同时已修改的文件：

| 文件 | 改动 |
|------|------|
| `dto/LicenseVerifyResponse.java` | 添加 `signature` 字段和 `buildSignContent()` 方法 |
| `service/LicenseService.java` | 注入 `RsaSignUtil`，所有响应添加签名 |
| `controller/LicenseController.java` | heartbeat 接口添加签名 |
| `application.yml` | 添加 `license.rsa.private-key` 配置 |

---

## 第三步：配置环境变量

### application.yml 配置（已添加）

```yaml
license:
  rsa:
    # 从环境变量读取私钥（Base64 编码的 PKCS#8 格式）
    private-key: ${LICENSE_RSA_PRIVATE_KEY:}
```

### 设置环境变量

**Linux/macOS：**
```bash
export LICENSE_RSA_PRIVATE_KEY="MIIEvgIBADANBgkqhkiG9w0BAQEFAASC..."
```

**Windows：**
```cmd
set LICENSE_RSA_PRIVATE_KEY=MIIEvgIBADANBgkqhkiG9w0BAQEFAASC...
```

**生产环境（systemd service）：**
```ini
[Service]
Environment="LICENSE_RSA_PRIVATE_KEY=MIIEvgIBADANBgkqhkiG9w0BAQEFAASC..."
```

---

## 第四步：签名格式说明

### /verify 接口签名格式

```
签名内容 = "valid|tier|expiresAt|serverTime"
```

| 字段 | 类型 | 说明 | 示例 |
|------|------|------|------|
| valid | boolean | 验证是否通过 | `true` / `false` |
| tier | string | 产品等级（失败时为空） | `basic` / `test` / `` |
| expiresAt | string | 过期时间 ISO8601（失败时为空） | `2026-12-31T23:59:59Z` / `` |
| serverTime | long | 服务器时间戳（毫秒） | `1706947200000` |

**示例：**
```
成功: true|basic|2026-12-31T23:59:59Z|1706947200000
失败: false|||1706947200000
```

### /heartbeat 接口签名格式

```
签名内容 = "valid|daysRemaining|serverTime"
```

| 字段 | 类型 | 说明 | 示例 |
|------|------|------|------|
| valid | boolean | 心跳是否有效 | `true` / `false` |
| daysRemaining | int | 剩余天数（失败时为 0） | `30` / `0` |
| serverTime | long | 服务器时间戳（毫秒） | `1706947200000` |

**示例：**
```
成功: true|30|1706947200000
失败: false|0|1706947200000
```

---

## 第五步：测试验证

### 1. 单元测试

```java
@SpringBootTest
public class RsaSignTest {
    
    @Autowired
    private RsaSignUtil rsaSignUtil;
    
    @Test
    public void testSign() {
        String content = "true|basic|2026-12-31T23:59:59Z|1706947200000";
        String signature = rsaSignUtil.sign(content);
        
        assertNotNull(signature);
        System.out.println("签名内容: " + content);
        System.out.println("签名结果: " + signature);
    }
}
```

### 2. 接口测试

```bash
# 测试 verify 接口
curl -X POST http://localhost:8080/api/api/v1/license/verify \
  -H "Content-Type: application/json" \
  -d '{
    "key": "your-test-key",
    "deviceId": "test-device-001"
  }'

# 检查响应中是否有 signature 字段
```

### 3. 签名验证脚本（Node.js）

可以用这个脚本验证服务端签名是否正确：

```javascript
const crypto = require('crypto');

// 公钥（从服务端获取）
const PUBLIC_KEY = `-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8A...
-----END PUBLIC KEY-----`;

// 从接口响应中获取
const response = {
  valid: true,
  license: { tier: 'basic', expiresAt: '2026-12-31T23:59:59Z' },
  serverTime: 1706947200000,
  signature: 'xxx...'
};

// 拼接签名内容
const signContent = `${response.valid}|${response.license?.tier || ''}|${response.license?.expiresAt || ''}|${response.serverTime}`;

// 验证签名
const verifier = crypto.createVerify('SHA256');
verifier.update(signContent);
const isValid = verifier.verify(PUBLIC_KEY, response.signature, 'base64');

console.log('签名内容:', signContent);
console.log('验证结果:', isValid ? '✅ 通过' : '❌ 失败');
```

---

## 响应示例

### 验证成功

```json
{
  "code": 200,
  "data": {
    "valid": true,
    "license": {
      "tier": "basic",
      "tierName": "基础版",
      "expiresAt": "2026-12-31T23:59:59",
      "daysRemaining": 330,
      "keyType": "standard",
      "features": ["feature1", "feature2"]
    },
    "device": {
      "deviceId": "xxx",
      "deviceLimit": 2,
      "boundDevices": 1,
      "isCurrentBound": true
    },
    "serverTime": 1706947200000,
    "signature": "Base64编码的RSA签名..."
  }
}
```

### 验证失败

```json
{
  "code": 200,
  "data": {
    "valid": false,
    "errorCode": 1002,
    "errorMessage": "授权已过期",
    "serverTime": 1706947200000,
    "signature": "Base64编码的RSA签名..."
  }
}
```

---

## 检查清单

代码改动已完成，只需执行以下步骤：

- [ ] 运行 `RsaKeyGenerator.java` 生成密钥对
- [ ] 私钥配置到服务端环境变量 `LICENSE_RSA_PRIVATE_KEY`
- [ ] 重启服务端
- [ ] 本地测试验证（调用 /verify 接口检查是否返回 signature）
- [ ] 把公钥发给客户端

---

## 完成后

请把生成的**公钥**发给客户端开发，格式如下：

```
-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...
-----END PUBLIC KEY-----
```

或者 Base64 单行格式（去掉头尾和换行）：

```
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...
```

客户端将更新公钥并启用 RSA 验证功能。
