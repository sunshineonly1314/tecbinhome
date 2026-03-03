# TecbinAI 多版本产品体系 & 激活码升级方案

> 版本：v3.0 | 日期：2026-03-03 | 状态：前后端接口约定已对齐，可进入开发

---

## 一、背景

现有产品只有 basic/test 两个版本，所有付费用户功能完全一样。现需要：
1. 支持多版本（基础版、高级版等），不同版本功能不同
2. 支持升级码（基础版用户补差价升级高级版）
3. 支持扩展包（Skills精品、Skills1、Skills2行业版等独立叠加包）
4. **老客户端完全不受影响**

---

## 二、产品版本体系

### 2.1 版本层级

| 版本 | 激活码前缀 | tier 值 | 有效期 | 定价 |
|------|-----------|---------|--------|------|
| 测试版 | `test-*` | test | 7天 | 免费 |
| 试用版 | `trial-*` | trial | 7天 | 免费 |
| 基础版 | `clawd-*` | basic | 365天 | 99元/年 |
| 高级版 | `clpro-*` | pro | 365天 | 299元/年 |

### 2.2 激活码分三大类

```
激活码
 ├── 版本激活码（决定用户基础版本）
 │    ├── clawd-*  → basic
 │    └── clpro-*  → pro
 │
 ├── 升级码（改变用户基础版本，一次性消耗）
 │    └── upg-bp-* → basic 升到 pro
 │
 └── 扩展包码（叠加功能，不改变基础版本，独立到期）
      ├── skill-精品-*   → Skills精品包
      ├── skill-s1-*     → Skills1
      └── skill-s2-*     → Skills2行业版
```

### 2.3 各版本功能对比

| 功能 | 基础版 (basic) | 高级版 (pro) |
|------|--------------|-------------|
| 基础聊天 | ✅ | ✅ |
| 基础Skills | ✅ | ✅ |
| 7天历史记录 | ✅ | - |
| 高级Skills | - | ✅ |
| 无限历史记录 | - | ✅ |
| 优先响应 | - | ✅ |
| 高级模型 | - | ✅ |

扩展包功能在基础版/高级版基础上叠加，独立购买、独立到期。

---

## 三、升级流程设计

### 3.1 补差价升级（Basic → Pro）

```
用户当前：clawd-xxx（基础版，剩余200天）
用户购买升级码：upg-bp-yyy

操作步骤：
1. 用户在客户端输入升级码 upg-bp-yyy
2. 客户端自动带上当前主激活码 clawd-xxx
3. 调用 POST /api/v1/license/upgrade
4. 服务端验证通过后：
   - clawd-xxx 的 tier 从 basic 改为 pro
   - 到期时间不变（剩余200天继续享受pro权益）
   - 升级码 upg-bp-yyy 标记为已使用（exhausted）
5. 客户端刷新权限，展示高级版功能
```

### 3.2 扩展包激活

```
用户当前：clawd-xxx（pro版）
用户购买扩展码：skill-s1-zzz

操作步骤：
1. 用户输入 skill-s1-zzz
2. 客户端带上当前主激活码
3. 调用 POST /api/v1/license/upgrade
4. 服务端验证通过后：
   - skill-s1-zzz 绑定到 clawd-xxx
   - 扩展包独立到期（从激活时起365天）
5. 客户端刷新权限，展示新增扩展功能
```

### 3.3 升级定价

| 升级路径 | 价格 |
|---------|------|
| Basic → Pro | 200元（补差价） |
| 任意版本 + Skills精品 | 79元/年 |
| 任意版本 + Skills1 | 59元/年 |
| 任意版本 + Skills2行业 | 99元/年 |

升级码购买后30天内需使用，过期失效。

---

## 四、接口设计

### 4.1 现有接口变更：POST /api/v1/license/verify

**请求：不变。**

**响应：只追加新字段，不修改、不删除任何老字段。**

老客户端收到新字段会自动忽略（JSON标准行为），零影响。

新增字段（在 license 对象内）：

```json
{
  "valid": true,
  "license": {
    "tier": "pro",
    "tierName": "高级版",
    "features": ["basic_chat", "basic_skills", "advanced_skills",
                 "history_unlimited", "priority_response", "advanced_model"],

    "addons": [],

    "upgradeAvailable": {
      "targetTier": "pro",
      "targetTierName": "高级版",
      "upgradePrice": 200,
      "description": "补差价升级高级版"
    }
  }
}
```

说明：
- `addons`：**始终返回数组**（空数组 `[]` 或有内容），客户端不用判断 undefined
- `upgradeAvailable`：当前版本可升级的信息，无可升级则不返回（null）
- 老客户端不认识这两个字段，JSON反序列化时自动跳过

### 4.2 新增接口：POST /api/v1/license/upgrade

用途：升级码激活 / 扩展包激活（统一入口）

请求：

```json
{
  "currentKey": "clawd-xxx-xxxxx",
  "upgradeKey": "upg-bp-yyy-yyyyy",
  "deviceId": "32位hex",
  "timestamp": 1704067200000,
  "nonce": "random_16",
  "sign": "HMAC-SHA256签名"
}
```

**签名 payload 格式（与 verify 一致）：**

```
HMAC-SHA256(currentKey|deviceId|timestamp|nonce, secretKey)
```

> 用 currentKey（主激活码）作为签名中的 key 部分，和 verify 的 `key|deviceId|timestamp|nonce` 保持一致。signVersion 也同样支持 v1/v2。

成功响应：

```json
{
  "success": true,
  "upgradeType": "tier_upgrade",
  "fromTier": "basic",
  "toTier": "pro",
  "message": "升级成功！已从基础版升级为高级版",
  "license": {
    "tier": "pro",
    "tierName": "高级版",
    "expiresAt": "2026-09-20T00:00:00",
    "features": ["..."],
    "addons": []
  },
  "signature": "RSA签名（格式与verify一致：valid|tier|expiresAt|serverTime）",
  "signatureV2": "RSA v2签名",
  "serverTime": 1704067200000
}
```

> upgrade 响应的 RSA 签名格式与 verify 完全一致：`true|{newTier}|{expiresAt}|{serverTime}`

upgradeType 取值：
- `"tier_upgrade"` — 版本升级（basic→pro）
- `"addon"` — 扩展包激活

错误响应：

```json
{
  "success": false,
  "errorCode": 2001,
  "errorMessage": "升级码无效或已使用",
  "expiredAt": "2026-02-15T00:00:00"
}
```

> 错误码 2004（过期）时，额外返回 `expiredAt` 字段，方便客户端展示"该升级码已于 xxx 过期"。

### 4.3 新增错误码

| 错误码 | 含义 | 客户端建议行为 |
|-------|------|--------------|
| 2001 | 升级码/扩展码不存在或已使用 | 提示"激活码无效，请检查输入" |
| 2002 | 当前版本不匹配（已是Pro再用Basic→Pro升级码） | 提示"您已是高级版，无需升级" |
| 2003 | 主激活码无效或已过期 | 提示"请先确保您有有效的激活码" |
| 2004 | 升级码/扩展码已过期（附带 expiredAt） | 提示"该激活码已于 {expiredAt} 过期" |
| 2005 | 扩展包重复激活 | 提示"该扩展包已激活" |

### 4.4 新增接口：POST /api/v1/license/features（可选）

查询完整权限清单（版本自带 + 扩展包叠加），客户端可在需要时主动拉取。

---

## 五、前后端对齐结论（客户端已评审）

### 5.1 激活码输入：方案A（统一输入框） ✅ 已确认

沿用现有 `license-dialogs.ts` 的 `renderActivationDialog` 统一输入框，扩展前缀判断：

| 前缀 | 动作 |
|------|------|
| `clawd-*` / `clpro-*` | 调 /verify（首次激活） |
| `upg-*` | 调 /upgrade（需要先有 currentKey） |
| `skill-*` | 调 /upgrade（需要先有 currentKey） |

### 5.2 功能门控：有基础，需扩展 UI 层

客户端现状：
- `hasLicenseFeature()` 三级检查已存在（Node 侧 license-check.ts）
- 用于控制 extension 加载
- **缺少 UI 层的通用门控组件**（"升级解锁此功能"遮罩/提示）
- 需要新建 UI 层 feature gate 组件

### 5.3 版本信息展示：需新建

客户端现有 UI 只有激活对话框、过期提醒弹窗、设备管理弹窗。**没有常驻的"我的授权"信息展示区域**，需要新建。

### 5.4 扩展包 UI：集成在"我的授权"面板 ✅ 已确认

不单独建入口，在"我的授权"面板里列出已激活扩展包即可。

### 5.5 客户端工作量评估

| 模块 | 估量 |
|------|------|
| 类型定义扩展（addons、upgradeAvailable 等） | 小 |
| 前缀路由逻辑（识别前缀分发接口） | 小 |
| /upgrade API 调用（复用签名逻辑） | 小 |
| 2001-2005 错误码处理 | 小 |
| Gateway 新增 license.upgrade 方法 | 小 |
| **"我的授权"面板（新建）** | **中** |
| **功能门控 UI 组件（新建）** | **中** |
| 升级成功弹窗 + 新功能列表展示 | 小 |
| 扩展包列表展示 + 各自到期时间 | 小-中 |
| 本地缓存刷新（升级后重新 verify） | 小 |

总体：**中等偏大**，核心新增是"我的授权"面板和功能门控 UI 组件。

---

## 六、已对齐的分歧项

### ~~分歧1：版本号格式~~  ✅ 已解决

**问题**：客户端当前版本是 `1.6.1` 格式，方案文档用 `2026.3.0`。

**结论：服务端适配客户端，不改客户端版本号格式。**

- 服务端 `compareVersion()` 已验证能正确比较 `1.6.1` / `1.7.0` 格式
- `isMultiTierClient()` 改为按客户端实际版本号判断：

```java
// 多版本体系支持：客户端 >= 1.7.0
private boolean isMultiTierClient(String appVersion) {
    if (!StringUtils.hasText(appVersion)) return false;
    return compareVersion(appVersion, "1.7.0") >= 0;
}
```

版本分层更新：

| 客户端版本 | 行为 |
|-----------|------|
| < 1.6.0（旧版） | 完全不变 |
| >= 1.6.0 且 < 1.7.0（当前版本） | verify 返回照旧，新字段被自动忽略 |
| >= 1.7.0（新版） | 支持多版本体系、升级码、扩展包 |

### ~~分歧2：tier 值命名~~  ✅ 已解决

**问题**：客户端 types 里定义了 `"professional"`，方案用 `"pro"`。

**结论：统一为 `pro`。**

- 服务端：tier 字段存 `pro`（短，与前缀 `clpro-` 一致）
- 客户端：types.ts 的 tier 联合类型改为 `"basic" | "pro" | "test"`
- 废弃 `"professional"` 和 `"enterprise"`（现阶段不需要）

### ~~分歧3：trial 和 test 的关系~~  ✅ 已解决

**问题**：trial-* 和 test-* 同时存在还是替代关系？

**结论：两者并存，用途不同。**

| 前缀 | 用途 | tier | 有效期 |
|------|------|------|--------|
| `test-*` | 内部测试（给开发/QA） | test | 7天 |
| `trial-*` | 用户试用（给潜在客户） | trial | 7天 |

客户端 brand 前缀验证需同时接受两者。

### ~~分歧4：签名格式~~  ✅ 已解决

**问题**：/upgrade 接口的签名格式？

**结论：请求签名和响应签名都与 verify 完全一致。**

- **请求 HMAC 签名**：`HMAC-SHA256(currentKey|deviceId|timestamp|nonce, secretKey)`
  - 用 currentKey（主激活码）作为 payload 中的 key
  - signVersion 支持 v1/v2，复用同一套签名逻辑
- **响应 RSA 签名**：`sign(true|{newTier}|{expiresAt}|{serverTime})`
  - 升级成功后按新 tier 签名
  - 双签名 v1+v2 都返回

### ~~分歧5：升级码过期信息~~  ✅ 已解决

**问题**：错误码 2004 能否返回过期时间？

**结论：可以。**

错误码 2004 的响应增加 `expiredAt` 字段：

```json
{
  "success": false,
  "errorCode": 2004,
  "errorMessage": "该激活码已过期",
  "expiredAt": "2026-02-15T00:00:00"
}
```

### ~~分歧6：addons 字段空值处理~~  ✅ 已解决

**问题**：无扩展包时 addons 返回空数组还是不返回？

**结论：始终返回空数组 `[]`。**

客户端代码更简洁，不用判断 `undefined`。

### ~~分歧7：feature code 映射~~  ✅ 已解决

**问题**：方案文档中的 feature code（`basic_chat`、`advanced_skills`）与客户端现有的（`agent-team`、`orchestrator`、`memory-core`）不一致。

**结论：方案A — 两套并存。**

- 服务端 features 数组同时返回两套 code
- 老 code（`agent-team` 等）保证老客户端兼容
- 新 code（`advanced_skills` 等）供新客户端功能门控 UI 使用
- tier_config 表中两套 code 都配置
- 客户端零迁移，无 breaking change

---

## 七、新老版本适配（重点）

### 7.1 核心原则

**老客户端（所有已发布版本）完全不受影响，零感知、零改动。**

### 7.2 版本分层

| 客户端版本 | 行为 |
|-----------|------|
| < 1.6.0（旧版） | 完全不变，和今天一模一样 |
| >= 1.6.0 且 < 1.7.0（当前版本） | verify 返回照旧，新字段被自动忽略，不认识 /upgrade 接口所以不会调 |
| >= 1.7.0（新版） | 支持多版本体系、升级码、扩展包 |

### 7.3 verify 接口兼容性

| 项目 | 老客户端影响 | 原因 |
|------|-----------|------|
| 新增 addons 字段 | 无 | JSON反序列化自动跳过未知字段 |
| 新增 upgradeAvailable 字段 | 无 | 同上 |
| tier 值出现 "pro" | 无 | 老客户端不读 tier 做 UI 差异化 |
| features 列表变长 | 无 | 老客户端的 hasLicenseFeature 检查的是老 code，新 code 不影响 |
| 签名内容含 tier | 无 | 老客户端持有的 clawd-* 码 tier 还是 basic，签名不变 |

### 7.4 后端版本判断（沿用现有模式）

```java
// 现有的（单设备模式支持）
private boolean isNewVersionClient(String appVersion) {
    if (!StringUtils.hasText(appVersion)) return false;
    return compareVersion(appVersion, "1.6.0") >= 0;
}

// 新增的（多版本体系支持）
private boolean isMultiTierClient(String appVersion) {
    if (!StringUtils.hasText(appVersion)) return false;
    return compareVersion(appVersion, "1.7.0") >= 0;
}
```

verify 内部逻辑：

```java
if (isMultiTierClient(appVersion)) {
    // 新版：根据 tier 从配置表读取对应 features
    info.setFeatures(getTierFeatures(key.getTier()));
    info.setAddons(getActiveAddons(key.getId()));
    if ("basic".equals(key.getTier())) {
        info.setUpgradeAvailable(buildUpgradeHint());
    }
} else {
    // 老版：原封不动返回 BASIC_FEATURES
    info.setFeatures(BASIC_FEATURES);
    // addons 和 upgradeAvailable 为 null，不输出
}
```

### 7.5 老客户端输入升级码/扩展码的处理

老客户端不认识 /upgrade 接口，但用户可能在老客户端输入升级码（当作普通激活码用）。

服务端在 verify 接口中做拦截：

```java
if ("upgrade".equals(key.getKeyType()) || "addon".equals(key.getKeyType())) {
    if (!isMultiTierClient(appVersion)) {
        return LicenseVerifyResponse.invalid(
            ERROR_KEY_NOT_FOUND,
            "此激活码需要客户端 1.7.0 及以上版本，请先更新客户端后使用"
        );
    }
}
```

老客户端看到的效果：提示"请先更新客户端"，不会出错、不会崩溃。

### 7.6 老客户端用户被管理员升级了 tier 怎么办

场景：管理员手动把某个 clawd-xxx 的 tier 从 basic 改成 pro。

| 行为 | 结果 |
|------|------|
| 老客户端调 verify | 返回 valid=true，tier=pro，但走老版分支，features 还是 BASIC_FEATURES |
| 功能表现 | 和之前完全一样 |
| 签名验证 | tier 变了签名也变了，但算法和密钥没变，正常通过 |

结论：**老客户端用户被升级后，功能体验不变，不会报错或崩溃。等用户更新到新版客户端后自动看到 Pro 功能。**

### 7.7 完整兼容矩阵

| 场景 | 老客户端 (<1.7.0) | 新客户端 (>=1.7.0) |
|------|---------|---------|
| 输入 clawd-* 激活 | ✅ 正常 | ✅ 正常 |
| 输入 clpro-* 激活 | ✅ 正常（但UI无差异） | ✅ 展示高级版 |
| 输入 upg-bp-* | ⚠️ 提示"请更新客户端至1.7.0" | ✅ 走升级流程 |
| 输入 skill-* | ⚠️ 提示"请更新客户端至1.7.0" | ✅ 走扩展包激活 |
| 日常使用 basic | ✅ 不变 | ✅ 不变 |
| 日常使用 pro | ✅ 能用，UI无差异 | ✅ 展示完整Pro功能 |
| 收到 addons 字段 | ✅ 自动忽略 | ✅ 正常解析 |
| 签名验证 | ✅ 不变 | ✅ 不变 |
| 设备绑定/切换 | ✅ 不变 | ✅ 不变 |
| 心跳/token | ✅ 不变 | ✅ 不变 |

---

## 八、数据库变更

### 8.1 已有表修改

```sql
-- verification_keys 表新增字段
ALTER TABLE verification_keys ADD COLUMN key_type VARCHAR(20) DEFAULT 'license'
  COMMENT '激活码类型: license(版本码)/upgrade(升级码)/addon(扩展包码)';

ALTER TABLE verification_keys ADD COLUMN upgrade_from_tier VARCHAR(20) NULL
  COMMENT '升级码专用：源版本';

ALTER TABLE verification_keys ADD COLUMN upgrade_to_tier VARCHAR(20) NULL
  COMMENT '升级码专用：目标版本';

ALTER TABLE verification_keys ADD COLUMN parent_key_id BIGINT NULL
  COMMENT '升级码/扩展包激活后关联到的主激活码ID';

ALTER TABLE verification_keys ADD COLUMN addon_type VARCHAR(50) NULL
  COMMENT '扩展包类型: skills_premium/skills_s1/skills_s2';

-- status ENUM 扩展（新增 exhausted 状态）
ALTER TABLE verification_keys
  MODIFY COLUMN status ENUM('active','expired','revoked','exhausted') DEFAULT 'active';
```

### 8.2 新增表

```sql
-- 版本功能配置表
CREATE TABLE tier_config (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    tier VARCHAR(20) NOT NULL,
    feature_code VARCHAR(50) NOT NULL,
    feature_name VARCHAR(100),
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tier, feature_code)
);

-- 升级记录表
CREATE TABLE upgrade_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    target_key_id BIGINT NOT NULL COMMENT '被升级的主激活码',
    upgrade_key_id BIGINT NOT NULL COMMENT '使用的升级码',
    from_tier VARCHAR(20) NOT NULL,
    to_tier VARCHAR(20) NOT NULL,
    upgraded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    operator_type VARCHAR(20) COMMENT 'user/admin',
    remark TEXT
);

-- 激活码功能权限表（扩展包用）
CREATE TABLE key_features (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_id BIGINT NOT NULL COMMENT 'FK: verification_keys.id',
    feature_code VARCHAR(50) NOT NULL,
    granted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NULL COMMENT '可独立过期',
    source VARCHAR(20) NOT NULL COMMENT 'tier/addon/upgrade',
    source_key_id BIGINT NULL COMMENT '来源激活码ID',
    UNIQUE(key_id, feature_code)
);
```

### 8.3 对现有数据的影响

- 所有现有激活码自动获得 `key_type='license'`（DEFAULT值）
- 所有现有激活码 tier 保持 `basic` 不变
- 新增字段都允许 NULL 或有合理默认值
- 不需要回填数据

---

## 九、管理后台变更

### 9.1 激活码生成

新增通用生成接口，支持生成任意类型激活码：

```
POST /api/v1/license/admin/generate

参数：
- type: "license" / "upgrade" / "addon"
- prefix: "clawd" / "clpro" / "upg-bp" / "skill-s1" / ...
- tier: "basic" / "pro"（版本码专用）
- fromTier / toTier（升级码专用）
- addonType（扩展包码专用）
- count: 生成数量
- validDays: 有效期

现有 clawd/test 生成接口保留，不影响现有运营操作。
```

### 9.2 管理页面新增

- 按类型筛选激活码（版本码 / 升级码 / 扩展码）
- 查看升级记录
- 版本功能配置管理

---

## 十、实施阶段

| 阶段 | 内容 | 前置依赖 |
|------|------|---------|
| **P0 - 后端基础** | 数据库迁移 + tier_config 配置表 + verify 接口支持 pro | 无 |
| **P0 - 管理端** | 生成 clpro-* 激活码的接口 | P0后端 |
| **P1 - 升级体系** | /upgrade 接口 + 升级逻辑 + 老版本拦截 | P0 |
| **P1 - 客户端** | 激活页改造 + 版本展示 + 功能门控 | P1后端 |
| **P2 - 扩展包** | skill-* 系列激活码 + 独立到期 | P1 |
| **P2 - 购买页** | 多版本展示 + 升级入口 | P1 |
| **P3 - 运营** | 销售统计按版本分类 + 完善管理后台 | P2 |

---

## 十一、接口约定最终确认（v3.0 对齐结果）

### 11.1 七项接口约定确认

| # | 事项 | 结论 | 状态 |
|---|------|------|------|
| 1 | /upgrade 请求路径 | `POST /api/v1/license/upgrade`，与 /verify 同级，sendRequest 多 URL 降级 | ✅ 确认 |
| 2 | /upgrade 请求体 | `{ currentKey, upgradeKey, deviceId, timestamp, nonce, sign, signVersion }` | ✅ 确认 |
| 3 | /upgrade 成功响应 | license 为完整 LicenseInfo（含 addons、features、upgradeAvailable） | ✅ 确认 |
| 4 | /upgrade 失败响应 | 失败时**不返回 license 字段**，客户端仅 success=true 时读取 license 是正确的 | ✅ 确认 |
| 5 | upgradeAvailable | verify 响应的 license 对象内直接包含，不需要单独接口 | ✅ 确认 |
| 6 | 心跳刷新 addons | **当前不返回**，客户端心跳缓存 addons 固定 [] 即可，后续按需扩展 | ✅ 确认 |
| 7 | appVersion 传参 | 字段名 `appVersion`，值格式 `"1.7.0"`，服务端 `isMultiTierClient()` 判断 | ✅ 确认 |

### 11.2 Feature Code 方案：两套并存 ✅ 已确认

服务端 features 数组同时返回两套 code：

```
basic 版 features:
["basic_chat", "basic_skills", "history_7days",
 "agent-team", "orchestrator", "memory-core"]

pro 版 features:
["basic_chat", "basic_skills", "agent-team", "orchestrator", "memory-core",
 "advanced_skills", "history_unlimited", "priority_response", "advanced_model"]
```

- 老 code（agent-team 等）：保证老客户端 hasLicenseFeature() 继续工作
- 新 code（advanced_skills 等）：新客户端功能门控 UI 使用
- tier_config 表中两套 code 都配置
- 客户端零迁移，无 breaking change

### 11.3 心跳与 addons 的补充说明

心跳响应（HeartbeatResponse）现有字段：
```
valid, daysRemaining, serverTime, revoked, tierLimit,
sessionSalt, saltExpiresAt, signature, signatureV2
```

不含 features / addons。原因：
- addons 变化频率极低（仅用户主动激活扩展包时变化）
- 激活扩展包后客户端会立即重新 verify 获取最新 addons
- 如果后续需要"管理员后台给用户加扩展包"场景，再扩展心跳

### 11.4 客户端已完成的改动清单

| 模块 | 状态 |
|------|------|
| tier 联合类型统一为 `"basic" \| "pro" \| "test" \| "trial"` | ✅ 已完成 |
| LicenseInfo 新增 addons / upgradeAvailable 字段 | ✅ 已完成 |
| LicenseUpgradeErrorCode 枚举（2001-2005） | ✅ 已完成 |
| upgradeLicense() 函数（复用签名逻辑） | ✅ 已完成 |
| 前缀路由（clawd/clpro → verify, upg/skill → upgrade） | ✅ 已完成 |
| Gateway license.upgrade handler | ✅ 已完成 |
| 升级成功/失败弹窗 | ✅ 已完成 |
| "我的授权"侧栏卡片 | ✅ 已完成 |
| 功能门控组件（renderFeatureGate / hasFeature） | ✅ 已完成 |
| 离线缓存兼容（addons + HMAC 防篡改） | ✅ 已完成 |
| tsc --noEmit 类型检查 | ✅ 通过 |

---

## 十二、风险与注意事项

| 风险 | 等级 | 应对 |
|------|------|------|
| 老客户端崩溃 | 低 | verify 只追加字段，不改不删；升级码走友好提示 |
| status ENUM 修改锁表 | 中 | 选择低峰期执行，或改用 VARCHAR |
| 客户端缓存导致升级后功能未刷新 | 中 | 客户端已实现升级后重新 verify 刷新 |
| 老客户端用户买了扩展包却看不到 | 低 | 通过 forceUpdate 通知推更新；购买页面说明需要最新客户端 |
