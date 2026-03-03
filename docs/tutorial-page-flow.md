# 教程页面 (Tutorial Page) 技术流程文档

> 最后更新：2026-01-29  
> 文档版本：v1.0

---

## 1. 页面概述

### 1.1 基本信息

| 项目 | 内容 |
|------|------|
| 路由路径 | `/tutorial` |
| 页面组件 | `frontend/src/views/Tutorial.vue` |
| 页面标题 | `安装教程 - Tecbinai` |
| 访问权限 | 无需登录，公开页面 |
| 主要功能 | ClawdCN Windows 便携版安装指南 |

### 1.2 页面定位

教程页面是一个**静态内容展示页**，引导用户完成 ClawdCN 的安装配置流程。页面内容在前端组件内硬编码，不依赖后端数据加载。

---

## 2. 页面入口

用户可以从以下位置访问教程页面：

| 入口位置 | 文件路径 | 描述 |
|----------|----------|------|
| 导航栏 | `components/Navbar.vue` | 顶部导航「教程」链接 |
| 首页 Hero | `views/Home.vue` | 「开始安装」按钮 |
| 首页 | `views/Home.vue` | 「查看使用教程」按钮 |
| 个人中心 | `views/Profile.vue` | 教程快捷入口 |
| 页脚 | `components/Footer.vue` | 底部链接 |

---

## 3. 页面结构

### 3.1 整体布局

```
┌─────────────────────────────────────────────────────────────┐
│                    顶部进度条 (Sticky)                        │
│  [01 下载] [02 解压] [03 配置] [04 验证] [05 完成]  约5分钟    │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│                     Hero 区域                                │
│          ClawdCN 安装指南 - Windows 便携版                    │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   Step 01: 下载安装包                                        │
│   - 文件信息（名称、大小、系统要求）                          │
│   - Node.js 内置说明                                         │
│   - 阿里云盘下载按钮                                         │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   Step 02: 解压并启动                                        │
│   - 解压步骤说明                                             │
│   - 运行 setup.bat                                           │
│   - 访问配置页面地址                                         │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   Step 03: 配置 AI 模型与通讯渠道                            │
│   - AI 模型选择卡片（5种模型）                               │
│   - 通讯渠道 Tab（飞书/钉钉配置步骤）                        │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   Step 04: 购买秘钥 & 激活验证                               │
│   - 闲鱼购买链接                                             │
│   - 秘钥验证输入框 + 验证按钮                                │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   Step 05: 安装完成                                          │
│   - 完成提示                                                 │
│   - Web 控制台地址                                           │
│   - 日常启动说明                                             │
│                                                              │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│   帮助与反馈                                                 │
│   - 留言反馈按钮 → 弹窗表单                                  │
│                                                              │
└─────────────────────────────────────────────────────────────┘
```

### 3.2 步骤定义

```typescript
const steps = [
  { id: 'download', num: '01', title: '下载安装包', time: '约1分钟' },
  { id: 'start', num: '02', title: '解压并启动', time: '约1分钟' },
  { id: 'config', num: '03', title: '配置 AI 模型与通讯渠道', time: '约2-3分钟' },
  { id: 'verify', num: '04', title: '购买秘钥 & 激活验证', time: '约30秒' },
  { id: 'complete', num: '05', title: '安装完成', time: '-' },
]
```

---

## 4. 核心功能

### 4.1 滚动进度追踪

**功能描述**：根据用户滚动位置，自动高亮当前步骤，并更新顶部进度条状态。

**实现逻辑**：

```typescript
// 滚动监听
function handleScroll() {
  const scrollY = window.scrollY + 150  // 150px 偏移量
  for (let i = steps.length - 1; i >= 0; i--) {
    const el = document.getElementById(steps[i].id)
    if (el && el.offsetTop <= scrollY) {
      activeStep.value = steps[i].id
      break
    }
  }
}

// 步骤状态计算
function getStepStatus(stepId: string) {
  const currentIndex = steps.findIndex(s => s.id === activeStep.value)
  const stepIndex = steps.findIndex(s => s.id === stepId)
  if (stepIndex < currentIndex) return 'completed'  // 已完成
  if (stepIndex === currentIndex) return 'active'   // 进行中
  return 'pending'                                   // 待完成
}
```

**状态样式**：

| 状态 | 样式描述 |
|------|----------|
| `completed` | 绿色对勾图标，透明度 70% |
| `active` | 绿色背景高亮，数字显示 |
| `pending` | 灰色默认状态 |

### 4.2 点击步骤跳转

```typescript
function scrollToStep(id: string) {
  const el = document.getElementById(id)
  if (el) {
    el.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }
}
```

### 4.3 AI 模型选择

**支持的模型**：

| 模型 ID | 名称 | 推荐模型名 | 申请地址 |
|---------|------|-----------|----------|
| `qwen` | 通义千问 | `qwen-max` | dashscope.console.aliyun.com |
| `deepseek` | DeepSeek | `deepseek-chat` | www.deepseek.com |
| `glm` | 智谱 GLM | `GLM-4.7` | bigmodel.cn |
| `doubao` | 字节豆包 | 需创建接入点 | console.volcengine.com/ark |
| `siliconflow` | 硅基流动 | `Qwen/Qwen2.5-72B-Instruct` | cloud.siliconflow.cn |

**交互**：点击卡片选中模型，显示对应的申请链接和推荐模型名。

### 4.4 通讯渠道配置

**Tab 切换**：飞书配置 / 钉钉配置

**飞书配置步骤**：
1. 登录飞书开放平台，创建企业自建应用
2. 获取 App ID 和 App Secret
3. 添加机器人能力并配置
4. 配置事件订阅，添加「接收消息」事件
5. 在 ClawdCN Web 页面填写配置并发布应用

**钉钉配置步骤**：
1. 登录钉钉开放平台，创建企业内部应用
2. 获取 AppKey 和 AppSecret
3. 开启机器人配置，设置 HTTP 消息接收模式
4. 配置消息接收地址
5. 在 ClawdCN Web 页面填写配置并发布应用

**Webhook 地址**：
- 飞书：`http://你的服务器地址:3001/feishu/webhook`
- 钉钉：`http://你的服务器地址:3002/dingtalk/webhook`

### 4.5 验证秘钥功能

**状态类型**：

```typescript
const verifyStatus = ref<'idle' | 'loading' | 'success' | 'error'>('idle')
```

**验证流程**：

```
用户输入秘钥 → 点击验证 → loading 状态
    ↓
调用 API: POST /api/verify-key
    ↓
  成功 → 显示成功消息
  失败 → 显示错误消息
```

**API 调用**：

```typescript
async function handleVerifyKey() {
  const response = await fetch('/api/verify-key', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ key: verifyKey.value.trim() }),
  })
  const data = await response.json()
  // 处理响应...
}
```

### 4.6 留言反馈功能

**弹窗表单字段**：
- `content`: 问题描述（必填，最大 2000 字）
- `contact`: 联系方式（可选）
- `page`: 页面标识，固定为 `'tutorial'`

**提交流程**：

```
打开弹窗 → 填写内容 → 提交
    ↓
调用 API: POST /api/feedback
    ↓
  成功 → 显示成功消息 → 2秒后自动关闭弹窗
  失败 → 显示错误消息
```

---

## 5. 后端 API 接口

### 5.1 验证秘钥接口

| 项目 | 内容 |
|------|------|
| 路径 | `POST /api/verify-key` |
| Controller | `VerifyKeyController.java` |
| Service | `VerificationKeyService.java` |

**请求体**：

```json
{
  "key": "clawd-1706500000000-a1b2c3d4"
}
```

**响应示例（成功）**：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "valid": true,
    "status": "active",
    "expiresAt": "2027-01-29T00:00:00",
    "message": "秘钥有效"
  }
}
```

**响应示例（失败）**：

```json
{
  "code": 200,
  "message": "秘钥无效或已过期",
  "data": {
    "valid": false,
    "status": "expired",
    "message": "秘钥已过期"
  }
}
```

### 5.2 反馈提交接口

| 项目 | 内容 |
|------|------|
| 路径 | `POST /api/feedback` |
| Controller | `FeedbackController.java` |
| Service | `FeedbackService.java` |

**请求体**：

```json
{
  "content": "在配置飞书时遇到问题...",
  "contact": "user@example.com",
  "page": "tutorial"
}
```

**响应示例**：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 123,
    "createdAt": "2026-01-29T10:30:00"
  }
}
```

---

## 6. 数据库表结构

### 6.1 verification_keys 表

```sql
CREATE TABLE verification_keys (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT COMMENT '用户 ID（可为空，预生成卡密）',
  key_value VARCHAR(128) UNIQUE NOT NULL COMMENT '秘钥值',
  purchase_order_id VARCHAR(128) COMMENT '闲鱼订单号',
  status ENUM('active', 'expired', 'revoked', 'exhausted') DEFAULT 'active',
  expires_at TIMESTAMP COMMENT '过期时间',
  use_count INT DEFAULT 0 COMMENT '已使用次数',
  max_use_count INT DEFAULT 2 COMMENT '最大使用次数',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
```

### 6.2 feedback 表

```sql
CREATE TABLE feedback (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  content TEXT NOT NULL COMMENT '反馈内容',
  contact VARCHAR(200) COMMENT '联系方式',
  page VARCHAR(50) COMMENT '来源页面',
  ip_address VARCHAR(64) COMMENT 'IP 地址',
  user_agent VARCHAR(512) COMMENT 'User Agent',
  status ENUM('pending', 'processed', 'ignored') DEFAULT 'pending',
  admin_note TEXT COMMENT '管理员备注',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

---

## 7. 配置项

教程页面使用的配置项来自 `frontend/src/config/site.ts`：

```typescript
export const siteConfig = {
  download: {
    clawbotcn: 'https://www.alipan.com/s/xxxxx',  // 阿里云盘下载链接
  },
  purchase: {
    xianyu: 'https://market.m.taobao.com/...',    // 闲鱼购买链接
  },
}
```

---

## 8. 数据流图

```
┌─────────────────────────────────────────────────────────────────────────┐
│                           教程页面数据流                                  │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  ┌──────────────┐                                                       │
│  │  页面加载     │                                                       │
│  └──────┬───────┘                                                       │
│         │                                                                │
│         ▼                                                                │
│  ┌──────────────────────────────────────────────────────┐               │
│  │  初始化步骤数据 (本地定义)                             │               │
│  │  - steps[]                                            │               │
│  │  - aiModels[]                                         │               │
│  │  - imTabs[]                                           │               │
│  └──────────────────────────────────────────────────────┘               │
│         │                                                                │
│         ▼                                                                │
│  ┌──────────────────────────────────────────────────────┐               │
│  │  用户交互                                              │               │
│  └──────┬───────────────────┬───────────────────┬───────┘               │
│         │                   │                   │                        │
│         ▼                   ▼                   ▼                        │
│  ┌────────────┐     ┌────────────┐      ┌────────────┐                  │
│  │   滚动     │     │  验证秘钥  │      │  提交反馈  │                  │
│  └─────┬──────┘     └─────┬──────┘      └─────┬──────┘                  │
│        │                  │                   │                          │
│        ▼                  ▼                   ▼                          │
│  ┌────────────┐     ┌────────────┐      ┌────────────┐                  │
│  │ 更新        │     │ POST       │      │ POST       │                  │
│  │ activeStep │     │ /api/      │      │ /api/      │                  │
│  │            │     │ verify-key │      │ feedback   │                  │
│  └─────┬──────┘     └─────┬──────┘      └─────┬──────┘                  │
│        │                  │                   │                          │
│        ▼                  ▼                   ▼                          │
│  ┌────────────┐     ┌────────────┐      ┌────────────┐                  │
│  │ 更新进度条  │     │ 显示结果   │      │ 显示成功   │                  │
│  │ 状态显示   │     │ 消息      │       │ 2秒后关闭  │                  │
│  └────────────┘     └────────────┘      └────────────┘                  │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 9. 相关文件清单

### 9.1 前端文件

| 文件路径 | 说明 |
|----------|------|
| `frontend/src/views/Tutorial.vue` | 教程页面主组件 |
| `frontend/src/router/index.ts` | 路由配置 |
| `frontend/src/config/site.ts` | 站点配置（下载链接、购买链接） |
| `frontend/src/stores/theme.ts` | 主题状态管理 |
| `frontend/src/components/Navbar.vue` | 导航栏（含教程入口） |
| `frontend/src/components/Footer.vue` | 页脚（含教程入口） |

### 9.2 后端文件

| 文件路径 | 说明 |
|----------|------|
| `backend/src/.../controller/VerifyKeyController.java` | 验证秘钥 Controller |
| `backend/src/.../controller/FeedbackController.java` | 反馈 Controller |
| `backend/src/.../service/VerificationKeyService.java` | 秘钥验证 Service |
| `backend/src/.../service/FeedbackService.java` | 反馈 Service |
| `backend/src/.../entity/VerificationKey.java` | 秘钥实体 |
| `backend/src/.../entity/Feedback.java` | 反馈实体 |
| `backend/src/.../dto/VerifyKeyRequest.java` | 验证请求 DTO |
| `backend/src/.../dto/VerifyKeyResponse.java` | 验证响应 DTO |
| `backend/src/.../dto/FeedbackRequest.java` | 反馈请求 DTO |

---

## 10. 辅助功能

### 10.1 复制到剪贴板

```typescript
async function copyToClipboard(text: string) {
  try {
    await navigator.clipboard.writeText(text)
    // 可添加 toast 提示
  } catch (err) {
    console.error('复制失败:', err)
  }
}
```

**使用场景**：
- 复制配置页面地址 `http://localhost:18789/setup`
- 复制飞书/钉钉 Webhook 地址

### 10.2 主题适配

页面支持亮色/暗色主题切换，通过 `themeStore.isDark` 判断当前主题：

```vue
<div :class="themeStore.isDark ? 'bg-dark-bg' : 'bg-light-bg'">
```

---

## 11. 注意事项

1. **页面内容为静态**：步骤说明、AI 模型列表等内容在前端硬编码，如需修改需更新 `Tutorial.vue`

2. **秘钥验证不需要登录**：验证秘钥功能是公开的，用户无需登录即可验证

3. **反馈自动记录来源**：提交反馈时会自动带上 `page: 'tutorial'` 标识来源

4. **下载链接配置化**：阿里云盘下载链接配置在 `site.ts` 中，便于统一管理

5. **滚动偏移量**：`handleScroll` 函数中使用 150px 偏移量，确保顶部进度条不遮挡内容

---

## 更新日志

| 日期 | 版本 | 变更内容 |
|------|------|----------|
| 2026-01-29 | v1.0 | 初版文档 |
