# Tecbinai 个人网站 PRD v2.3

> 最后更新：2026-01-28  
> 作者：Tecbin  
> 状态：待开发

---

## 1. 项目概述

### 1.1 核心定位
AGI 时代的 AI 赋能枢纽 —— 连接个人效率与企业生产力。

### 1.2 品牌人格
**Tecbin** —— 你的技术合伙人。理性、极客、有温度的工程专家。

### 1.3 核心主张
> **WAITING FOR AGI, ACTING NOW.**  
> 期待 AGI，但行动在当下。

### 1.4 Slogan
8年后端专家 | 拒绝 AI 焦虑，用技术加持生活，助力企业提效。

### 1.5 项目预警与致敬

**致敬**
- 本项目基于 **Moltbot & ClawdBot** 的思想与实践演进，向开源社区致敬与学习参考。
- 参考检索：[`https://github.com/search?q=moltbot&type=repositories`](https://github.com/search?q=moltbot&type=repositories)

**安全预警**
- 本项目非常强大，但也存在一定安全风险（例如：自动化执行、密钥/Token 管理、外部模型与第三方平台对接等）。
- 强烈建议：**在充分了解风险后再使用**，并优先采用最小权限、隔离部署、敏感信息不落盘/加密、日志脱敏等安全措施。

---

## 2. 技术架构

### 2.1 整体架构
```
┌─────────────┐     HTTPS      ┌─────────────┐      HTTP       ┌─────────────┐
│   用户浏览器  │ ──────────────▶│  Cloudflare │ ───────────────▶│   Nginx:80  │
└─────────────┘                └─────────────┘                 └──────┬──────┘
                                                                      │
                               ┌──────────────────────────────────────┼──────────────────────┐
                               │                                      │                      │
                               ▼                                      ▼                      ▼
                        ┌─────────────┐                        ┌─────────────┐        ┌─────────────┐
                        │  Vue3 静态   │                        │ SpringBoot  │        │  阿里云盘    │
                        │  资源 (CDN)  │                        │   API:8080  │        │  (安装包)    │
                        └─────────────┘                        └──────┬──────┘        └─────────────┘
                                                                      │
                                                                      ▼
                                                              ┌─────────────┐
                                                              │   MySQL     │
                                                              │  (用户/秘钥) │
                                                              └─────────────┘
        
```

### 2.2 技术栈

| 层级 | 技术选型 | 版本 |
|------|----------|------|
| 前端框架 | Vue 3 + Vite | Vue 3.4+ / Vite 5.x |
| UI 组件 | 自研 + Tailwind CSS | Tailwind 3.x |
| 状态管理 | Pinia | 2.x |
| 路由 | Vue Router | 4.x |
| 后端框架 | Spring Boot | 2.7.x |
| JDK 版本 | OpenJDK | **11 LTS** |
| 数据库 | MySQL | 8.0 |
| 认证框架 | Spring Security + JWT | - |
| Web 服务器 | Nginx | 1.24+ |

### 2.3 部署信息

| 项目 | 配置 |
|------|------|
| 云服务商 | 腾讯云 |
| 服务器地区 | 香港 |
| 域名 | www.tecbinai.com |
| DNS/CDN | Cloudflare (Flexible SSL 模式) |
| 静态资源 CDN | 腾讯云 CDN (100GB 配额) |
| 安装包存储 | 阿里云盘（分享链接供用户下载，**不限速**） |

### 2.4 SSL/HTTPS 配置
- **用户 → Cloudflare**：HTTPS (由 Cloudflare 提供免费证书)
- **Cloudflare → 源站**：HTTP (Flexible 模式)
- Nginx 监听 80 端口，无需本地 SSL 证书

---

## 3. 视觉设计规范

### 3.1 设计原则
- 支持系统自动跟随与手动切换主题
- 切换开关：精致的「胶囊拨杆」，置于导航栏右侧
- 全站中文显示，面向中文用户
- 追求高级质感，避免低端设备卡顿

### 3.2 暗色模式 (Dark Mode) - 默认
| 属性 | 值 |
|------|-----|
| 页面背景色 | `#050505` (接近纯黑的哑光灰) |
| 卡片背景色 | `#121212` (深灰，与页面背景形成层次) |
| 卡片边框 | `1px solid #333` (极细边框，区分层级) |
| 材质 | 深度磨砂玻璃，高光冷白，阴影深空蓝 |
| 主标题 | 纯白 `#FFFFFF` |
| 副标题 | 钛灰色 `#8E8E93` |
| 氛围 | 沉浸、专业、黑客精神 |

### 3.3 亮色模式 (Light Mode)
| 属性 | 值 |
|------|-----|
| 页面背景色 | `#F5F5F7` (陶瓷釉面灰白) |
| 卡片背景色 | `#FFFFFF` (纯白) |
| 卡片边框 | `1px solid #E5E5E5` (浅灰边框) |
| 材质 | 高透磨砂玻璃，投影柔和弥散 |
| 主标题 | 深碳灰 `#1D1D1F` |
| 副标题 | 中灰 `#6E6E73` |
| 氛围 | 通透、现代、极简主义 |

### 3.4 字体规范
| 用途 | 字体 | 备注 |
|------|------|------|
| 正文/标题 | `system-ui, -apple-system, sans-serif` | 系统默认无衬线字体 |
| 代码块/终端 | `ui-monospace, 'JetBrains Mono', 'Fira Code', monospace` | 优先系统等宽，再加载自定义 |
| 中文优先 | `"PingFang SC", "Microsoft YaHei"` | 兼容 macOS 和 Windows |

**终端演示区 (Live Terminal) 字体设置**
```css
.terminal, .code-block {
  /* 优先使用系统等宽字体，确保首屏极速渲染 */
  font-family: ui-monospace, 'JetBrains Mono', 'Fira Code', 'Consolas', 'Monaco', monospace;
  font-size: 14px;
  line-height: 1.6;
  font-feature-settings: 'liga' on; /* 启用连字特性 */
}
```

**字体加载策略（性能优化）**
- **优先 `ui-monospace`**：系统自带等宽字体，无需下载，首屏 LCP 极速达成
- **JetBrains Mono 子集化 (Subsetting)**：仅加载代码常用字符集（ASCII + 常用符号），减少 70%+ 体积
- **异步加载**：使用 `font-display: swap` 或 `optional`，避免 FOIT（不可见文本闪烁）

```css
/* 子集化字体加载示例 */
@font-face {
  font-family: 'JetBrains Mono';
  src: url('/fonts/JetBrainsMono-subset.woff2') format('woff2');
  font-weight: 400;
  font-style: normal;
  font-display: swap; /* 优先显示系统字体，异步加载自定义字体 */
  unicode-range: U+0020-007F, U+2000-206F; /* 仅加载 ASCII + 符号 */
}
```

### 3.5 Bento Grid 动态发光效果 (Glow Effect)

**设计理念**
- 2026 年设计趋势中，单纯的毛玻璃已不够，需引入**动态发光交互**
- 参考：Linear、Raycast 官网的卡片光晕效果

**交互效果**
- 鼠标在 Bento 卡片上移动时，卡片边缘产生**微弱的径向渐变光晕**
- 光晕跟随指针位置实时移动，产生"聚光灯"效果
- 鼠标离开卡片时，光晕平滑淡出

**实现方案**
```css
.bento-card {
  position: relative;
  background: var(--card-bg); /* #121212 暗色 / #FFFFFF 亮色 */
  border: 1px solid var(--card-border);
  border-radius: 16px;
  overflow: hidden;
}

/* 光晕层 - 通过 JS 动态更新 --mouse-x / --mouse-y */
.bento-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: radial-gradient(
    600px circle at var(--mouse-x, 50%) var(--mouse-y, 50%),
    rgba(100, 200, 255, 0.1),  /* 暗色模式：冷蓝光晕 */
    transparent 40%
  );
  opacity: 0;
  transition: opacity 0.3s ease;
  pointer-events: none;
}

.bento-card:hover::before {
  opacity: 1;
}
```

**JavaScript 交互**
```javascript
// 监听鼠标移动，更新光晕位置
document.querySelectorAll('.bento-card').forEach(card => {
  card.addEventListener('mousemove', (e) => {
    const rect = card.getBoundingClientRect()
    const x = ((e.clientX - rect.left) / rect.width) * 100
    const y = ((e.clientY - rect.top) / rect.height) * 100
    card.style.setProperty('--mouse-x', `${x}%`)
    card.style.setProperty('--mouse-y', `${y}%`)
  })
})
```

**性能考量**
- 使用 CSS `radial-gradient` 而非 Canvas，GPU 加速，低端设备友好
- 光晕半径适中（600px），避免过大计算开销
- `pointer-events: none` 确保不影响卡片内部交互

### 3.6 性能优化说明

**毛玻璃效果降级策略**
```css
/* 默认：高性能毛玻璃 */
.glass-panel {
  backdrop-filter: blur(20px);
  -webkit-backdrop-filter: blur(20px);
}

/* 低端设备 / 用户偏好减少动画 */
@media (prefers-reduced-motion: reduce) {
  .glass-panel {
    backdrop-filter: none;
    background: var(--card-bg); /* 回退到纯色背景 */
  }
  
  .bento-card::before {
    display: none; /* 禁用光晕效果 */
  }
}
```

**其他优化措施**
- 使用 `will-change: transform` 提示浏览器优化动画
- 动画帧率限制在 60fps，使用 `requestAnimationFrame` 节流
- 首屏关键 CSS 内联，非关键样式延迟加载

---

## 4. 页面架构

### 4.1 路由规划

| 路由 | 页面名称 | 说明 |
|------|----------|------|
| `/` | 首页 | Hero + 产品展示 + 媒体矩阵 |
| `/tutorial` | 安装教程 | 购买验证秘钥 + 安装文档 |
| `/skills` | 技能仓库 | 外部技能库聚合展示 |
| `/login` | 登录页 | 用户名密码登录/注册 |
| `/profile` | 个人中心 | 用户信息、验证秘钥管理（需登录） |

### 4.2 全局导航栏 (Global Nav)

```
┌────────────────────────────────────────────────────────────────────┐
│  [Logo] Tecbinai    首页 | 安装教程 | 技能仓库    [☀️/🌙] [GitHub] [登录/头像] │
└────────────────────────────────────────────────────────────────────┘
```

| 位置 | 内容 |
|------|------|
| 左侧 | Tecbinai Logo (SVG 极简线条) |
| 中间 | 首页 / 安装教程 / 技能仓库 |
| 右侧 | GitHub 图标 / 主题切换拨杆 / **登录按钮**（未登录）或**用户头像**（已登录，点击下拉菜单：个人中心/退出） |

---

## 5. 首页设计 (/)

### 5.1 Hero Section (首屏)

#### 左侧：个人 IP 与价值主张

**头像区**
- 位置：「Tecbinai / AIEngineering」标签下方，主标题上方
- 尺寸：80×80px，圆角矩形或圆形
- 细节：带有一圈极细的「呼吸灯」边框
  - 暗色模式：微弱绿色/蓝色光晕
  - 象征「在线/活跃」状态
- 交互：悬停放大 1.05，显示 Tooltip「Tecbin / 全栈开发」

**主标题**
```
WAITING FOR AGI, ACTING NOW.
```

**副标题**
```
8年大厂后端专家 | 拒绝 AI 焦虑，用技术助力企业增效，提速个人工作。
让 ClawdbotCN 成为你的全天候助手，享受科技带来的片刻自由。
```

**按钮组**
| 按钮 | 类型 | 行为 |
|------|------|------|
| 下载 ClawdbotCN (汉化版) | 主按钮 | 新窗口打开阿里云盘分享链接（不限速） |
| 开始安装 | 次按钮 | 跳转 `/tutorial` |

#### 右侧：动态演示终端 (Live Terminal)
- 暗色模式：黑客风终端
- 亮色模式：IDE 风格
- 内容：循环播放 ClawdbotCN 初始化日志动画

### 5.2 产品展示 (Product Showcase)

**标题**
```
ClawdbotCN —— 懂中文，大龙虾更懂中国企业与开发者
```

**Bento Grid 布局**

| 卡片 | 图标 | 描述 |
|------|------|------|
| 全流程中国本地化 | 🇨🇳 | 安装更简单 - 一键启动配置安装 |
| 网络更友好 | 🌐 | 国内用户无需科技可直接使用，国内Skills全汉化镜像自动匹配下载 |
| 对接更优惠的 Token 服务商 | 💰 | 福利价格，持续更新 |
| 持续更新 | 🔄 | 安全加固、Skills 技能智能推荐将持续维护更新 |
| 国产模型原生适配 | 🤖 | 内网直连 DeepSeek、通义、豆包、GLM智谱、腾讯混元、硅基流动、蚂蚁百灵 |
| IM 深度集成 | 💬 | 打通飞书与钉钉 |
| 全链路汉化 | 🌏 | Tecbin 加班重构 |

### 5.3 双轨赋能 (Dual Track)

| 方向 | 标题 | 描述 |
|------|------|------|
| 左侧 | For 个人 | 拒绝焦虑，享受便利 |
| 右侧 | For 企业 | 降本增效，私有部署 |

**私域引导**
- 通栏大卡片：「加入 Tecbin 的 AI 交流群」锁定长期AI进化
- 直接大卡片上，显示微信群二维码，增加滤镜保持与页面风格一致；

### 5.4 媒体矩阵 (Social Matrix)

| 平台 | 交互 | 备注 |
|------|------|------|
| 抖音 | 新窗口打开主页 | - |
| Bilibili | 新窗口打开主页 | - |
| 小红书 | 新窗口打开主页 | - |
| 微信公众号 | 悬停显示二维码 | TecbinAI |
| 微信视频号 | 悬停显示二维码 | Tecbin |

---

## 6. 安装教程页 (/tutorial)

### 6.1 页面布局
```
┌──────────────────────────────────────────────────┐
│  ┌──────────┐  ┌──────────────────────────────┐  │
│  │  目录大纲  │  │    [购买验证秘钥卡片 - 置顶]  │  │
│  │  (Sticky) │  │                              │  │
│  │           │  │        文档内容区域          │  │
│  │  0. 购买  │  │                              │  │
│  │  1. 前置  │  │                              │  │
│  │  2. 下载  │  │                              │  │
│  │  3. 配置  │  │                              │  │
│  │  4. 完成  │  │                              │  │
│  │           │  │                              │  │
│  └──────────┘  └──────────────────────────────┘  │
└──────────────────────────────────────────────────┘
```

### 6.2 购买验证秘钥（页面顶部，置顶显示）

**位置**：文档内容区域最顶部，独立卡片区域

**视觉设计**
- 卡片样式：毛玻璃背景，带有渐变边框（暗色模式：蓝绿渐变，亮色模式：金色渐变）
- 图标：🔑 钥匙图标（SVG，带动画效果）
- 标题：「启动 ClawdCN AI 大脑之旅」

**内容结构**
```
┌─────────────────────────────────────────────────────┐
│  🔑 启动 ClawdCN AI 大脑之旅                          │
│                                                      │
│  购买验证秘钥，解锁完整功能，享受持续更新与技术支持    │
│                                                      │
│  [ 前往购买 ] ← 主按钮（渐变背景，悬停发光）      │
│   您将获得：持续的ClawdCN玩法更新，后续安全的套件升级，AI持续学习群                                              │
│  💡 提示：购买后可在客户端使用您的验证秘钥    │
└─────────────────────────────────────────────────────┘
```

**交互特效**
1. **点击「前往购买」按钮后**：
   - 按钮触发「点击波纹」动画
   - 页面出现「感谢支持」弹窗（模态框，毛玻璃背景）
   - 弹窗内容：
     ```
     ┌──────────────────────────────────────────┐
     │            ✨ 感谢支持 ✨                 │
     │                                          │
     │  您的支持将用于支付本站运营费用，         │
     │  同时您将获得：                           │
     │    · 持续的 ClawdCN 玩法更新             │
     │    · 后续安全套件升级                    │
     │    · AI 持续学习群资格                   │
     │                                          │
     │  继续紧跟 AI 前沿，助你一臂之力！         │
     │                                          │
     │  ⚠️ 付款后，请查看闲鱼自动回复消息       │
     │     获取您的验证秘钥                      │
     │                                          │
     │  [ 确定，前往闲鱼 ]                       │
     └──────────────────────────────────────────┘
     ```
   - 用户点击「确定，前往闲鱼」后关闭弹窗
   - 同时新窗口打开闲鱼购买链接

2. **按钮悬停效果**：
   - 轻微放大（scale 1.02）
   - 边框光晕增强
   - 图标旋转 5 度

**技术实现**
- 咸鱼链接配置在 `siteConfig.purchase.xianyu` 中
- 弹窗使用 Vue Transition 组件实现淡入淡出动画
- 按钮点击事件：先显示弹窗，延迟 500ms 后打开新窗口

### 6.3 内容结构

#### 0. 购买验证秘钥（见 6.2）

#### 1. 前置准备
- Docker 环境检查
- Python 环境检查
- 提供一键检测脚本

#### 2. 下载与安装
- `git clone` 命令
- **一键安装包下载** → 阿里云盘分享链接（新窗口打开，不限速）

#### 3. 模型配置
- 如何获取 DeepSeek API Key
- 如何获取通义千问 API Key
- config 文件配置说明

#### 4. 接入 IM
- 飞书机器人创建（图文教程）
- 钉钉机器人创建（图文教程）

### 6.3 致谢与捐赠 (底部)

**视觉**：带有柔和边框的独立卡片

**文案**
```
「软件不易，感谢支持」
如果 ClawdbotCN 帮助你提升了效率，或增加了体验，欢迎请 Tecbin 喝一杯咖啡，
这将支持服务器节点的持续维护，后续TecBin也将对ClawdbotCN的安全性问题进行进一步深化。
```

**收款码设计**
| 位置 | 支付方式 | 边框颜色 |
|------|----------|----------|
| 左侧 | 微信支付 | 绿色微光 | 感谢助力
| 右侧 | 支付宝 | 蓝色微光 |感谢助力

**交互**
- 二维码默认「模糊遮罩」状态（防爬虫）
- 点击按钮后遮罩褪去，显示清晰二维码
- 底部小字：「支付备注请留言您的 ID，感谢！」

---

## 7. 用户登录系统

### 7.1 登录方式

**支持方式**
- 用户名 + 密码登录
- 新用户注册

**登录流程**
1. 用户点击导航栏「登录」按钮
2. 跳转至 `/login` 页面
3. 显示登录/注册表单：
   ```
   ┌─────────────────────────────┐
   │       登录 Tecbinai         │
   │                             │
   │  用户名: [____________]     │
   │  密  码: [____________]     │
   │                             │
   │  [登录]  没有账号？去注册    │
   └─────────────────────────────┘
   ```
4. 用户输入用户名密码，后端验证
5. 验证通过后，前端接收 JWT Token，存储到 localStorage
6. 跳转回原页面或首页

### 7.2 用户状态管理

**前端状态（Pinia Store）**
```typescript
interface UserState {
  isLoggedIn: boolean
  user: {
    id: string
    username: string
    nickname: string
    avatar: string
    hasValidKey: boolean  // 是否拥有有效验证秘钥
  } | null
  token: string | null
}
```

**后端 API**
| 接口 | 方法 | 说明 |
|------|------|------|
| `/api/auth/register` | POST | 用户注册 |
| `/api/auth/login` | POST | 用户登录 |
| `/api/auth/verify` | GET | 验证 Token 有效性 |
| `/api/auth/logout` | POST | 退出登录 |
| `/api/user/profile` | GET | 获取用户信息（需登录） |
| `/api/user/profile` | PUT | 更新用户信息（需登录） |
| `/api/user/password` | PUT | 修改密码（需登录） |
| `/api/user/keys` | GET | 获取用户验证秘钥列表（需登录） |

### 7.3 验证秘钥管理

**数据库设计**
```sql
-- 用户表
CREATE TABLE users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) UNIQUE NOT NULL,
  password VARCHAR(255) NOT NULL,
  nickname VARCHAR(64),
  avatar VARCHAR(512),
  email VARCHAR(128),
  created_at TIMESTAMP,
  updated_at TIMESTAMP
);

-- 验证秘钥表
CREATE TABLE verification_keys (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT,
  key_value VARCHAR(128) UNIQUE,
  purchase_order_id VARCHAR(128),  -- 咸鱼订单号
  status ENUM('active', 'expired', 'revoked'),
  expires_at TIMESTAMP,
  created_at TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(id)
);
```

**个人中心页面 (`/profile`)**
- 显示用户基本信息（头像、昵称、登录方式）
- 显示验证秘钥列表：
  - 秘钥值（部分隐藏，如 `clawd-****-xxxx`）
  - 状态（有效/已过期/已撤销）
  - 到期时间
  - 购买订单号
- 支持「复制秘钥」功能

### 7.4 权限控制

**路由守卫**
- `/profile` 需要登录，未登录跳转 `/login`
- 验证秘钥相关 API 需要登录 + 有效秘钥

**前端拦截器**
```typescript
// axios 请求拦截器
axios.interceptors.request.use(config => {
  const token = store.getters.token
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器 - Token 过期处理
axios.interceptors.response.use(
  response => response,
  error => {
    if (error.response?.status === 401) {
      store.dispatch('logout')
      router.push('/login')
    }
    return Promise.reject(error)
  }
)
```

---

## 8. 技能仓库页 (/skills)

### 8.1 核心概念：技能即模组 (Skills as Modules)

**设计理念**
> "Tecbin 是一个 AI 增强操作系统，每项技能都是可插拔的功能模组。"

将 AI 技能库、Prompt 模板、工具集合产品化、模组化。把每一项技术能力包装成一个可以在终端里"安装"的软件包，契合网站整体的极客风格。

**功能逻辑**
- 访客（开发者/企业用户）在这里浏览 Tecbin 整理的"AI 技术库存"
- 通过点击 `$ INSTALL`，引导用户查看该技能的详细案例、相关 Prompt 模板，或发起基于该技能的合作咨询

### 8.2 页面布局

```
┌─────────────────────────────────────────────────────────────────────────┐
│  [SYS: ONLINE]                                    [RAM: 64%] [LOAD: ▂▃▅] │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  ┌────────────────────────────────────────────────────────────────────┐ │
│  │ $ grep -r "skill name" ./store                              [🔍]  │ │
│  │ ──────────────────────────────────────────────────────────────────│ │
│  │ ::filter:ai  ::filter:prompt  ::filter:tool  ::filter:automation  │ │
│  └────────────────────────────────────────────────────────────────────┘ │
│                                                                          │
│  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐       │
│  │   SKILL-001      │  │   SKILL-002      │  │   SKILL-003      │       │
│  │   Prompt 工程    │  │   AI Agent 开发  │  │   自动化工作流   │       │
│  │   ★★★★☆ [4.8]   │  │   ★★★★★ [4.9]   │  │   ★★★★☆ [4.7]   │       │
│  │   $ INSTALL →    │  │   $ INSTALL →    │  │   $ INSTALL →    │       │
│  └──────────────────┘  └──────────────────┘  └──────────────────┘       │
│                                                                          │
│  ┌──────────────────┐  ┌──────────────────┐  ┌──────────────────┐       │
│  │   SKILL-004      │  │   SKILL-005      │  │   SKILL-006      │       │
│  │   知识库搭建     │  │   代码生成       │  │   数据分析       │       │
│  │   ★★★★☆ [4.6]   │  │   ★★★★★ [5.0]   │  │   ★★★★☆ [4.5]   │       │
│  │   $ INSTALL →    │  │   $ INSTALL →    │  │   $ INSTALL →    │       │
│  └──────────────────┘  └──────────────────┘  └──────────────────┘       │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

### 8.3 顶部交互区：命令行搜索 (CLI Search Interface)

**沉浸式搜索**
- 搜索栏设计成终端命令行风格，与首页 Live Terminal 视觉统一
- 占位符提示：`$ grep -r "skill name" ./store`
- 搜索图标使用等宽字体的 `[🔍]` 或 `[SEARCH]`

**参数化过滤标签**
```
::filter:ai        → AI 应用类技能
::filter:prompt    → Prompt 模板
::filter:tool      → 工具集合
::filter:automation → 自动化工作流
::filter:dev       → 开发者工具
::filter:enterprise → 企业级方案
```

**交互效果**
- 输入时实时过滤卡片（防抖 300ms）
- 点击标签即插入搜索条件
- 搜索框获取焦点时，光标闪烁动画（模拟终端）

### 8.4 系统状态栏 (System Status Bar)

**位置**：页面顶部通栏，与导航栏下方紧邻

**元素**
| 元素 | 说明 |
|------|------|
| `SYS: ONLINE` | 系统在线状态，绿色圆点呼吸灯 |
| `RAM: 64%` | 装饰性元素，可动态变化 |
| `LOAD: ▂▃▅▇` | ASCII 风格负载指示器，动态波动 |

**设计意图**
- 纯装饰性元素，增强"这是一个活着的系统"的氛围感
- 暗示 Tecbin 当前的工作状态/接单状态
- 与整体极客风格高度契合

### 8.5 技能卡片结构 (Skill Card)

每个卡片代表一项核心能力，信息层级清晰，兼顾极客感与可读性。

**A. 身份标识 (Header)**
```
┌──────────────────────────────────────────────────┐
│ ID_REF: SKILL-001            [DIFF: ●●●○○ MEDIUM] │
│                              [TYPE: AI-PROMPT]    │
```
- `ID_REF`：货架式编号，增加系统感
- 右上角胶囊标签：难度等级、技能类型

**难度等级**
| 标识 | 含义 |
|------|------|
| `DIFF: ●○○○○ BASIC` | 入门级，无需技术背景 |
| `DIFF: ●●●○○ MEDIUM` | 中等，需要基础了解 |
| `DIFF: ●●●●● EXPERT` | 专家级，需要深度实践 |

**类型标签**
| 标签 | 颜色（暗色模式） |
|------|------------------|
| `AI-PROMPT` | 紫色 `#9B59B6` |
| `AI-AGENT` | 蓝色 `#3498DB` |
| `TOOL-KIT` | 绿色 `#2ECC71` |
| `WORKFLOW` | 橙色 `#E67E22` |
| `ENTERPRISE` | 金色 `#F1C40F` |

**B. 能力量化 (Title & Rating)**
```
│ ┌─────┐                                          │
│ │ 🧠  │  Prompt 工程师                           │
│ └─────┘  PROMPT ENGINEERING                      │
│          ★★★★☆ [4.8] · 128 次安装               │
```
- 抽象图标：每个技能配对应 SVG 图标
- 中英文双标题：增加国际化感
- 星级评分：5 星制 + 具体分值，比"精通"更有数据感
- 安装次数：社会认同指标

**C. 应用场景 (Use Case)**
```
│ ────────────────────────────────────────────────│
│ 掌握 Prompt 设计原理，让 AI 输出更精准、更可控。 │
│ 适用于内容创作、代码生成、数据分析等场景。       │
│                                                  │
│ 包含：                                           │
│ · 12 套生产级 Prompt 模板                        │
│ · Chain-of-Thought 思维链实战                    │
│ · 企业级 Prompt 管理最佳实践                     │
```
- **核心原则**：描述能解决什么问题，而非堆砌关键词
- 强调实战价值与交付物

**D. 行动点 (CTA)**
```
│ ────────────────────────────────────────────────│
│                        [ $ INSTALL →           ] │
└──────────────────────────────────────────────────┘
```
- 底部通栏按钮，终端命令风格
- 悬停效果：背景渐变 + 光晕增强
- 点击后行为：展开详情 / 跳转详情页 / 触发咨询弹窗

### 8.6 卡片视觉规范

**尺寸与间距**
| 属性 | 值 |
|------|-----|
| 卡片宽度 | `320px`（桌面端 3 列布局） |
| 卡片高度 | 自适应，最小 `280px` |
| 卡片间距 | `24px` |
| 内边距 | `20px` |
| 圆角 | `16px` |

**暗色模式**
```css
.skill-card {
  background: #121212;
  border: 1px solid #333;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.3);
}

.skill-card:hover {
  border-color: #555;
  box-shadow: 0 8px 32px rgba(100, 200, 255, 0.1);
}
```

**亮色模式**
```css
.skill-card {
  background: #FFFFFF;
  border: 1px solid #E5E5E5;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.05);
}

.skill-card:hover {
  border-color: #CCC;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.1);
}
```

**动态发光效果**
- 复用首页 Bento Grid 的 Glow Effect（见 3.5 节）
- 鼠标移入时，卡片边缘产生径向渐变光晕

### 8.7 技能详情展开 (Expanded View)

点击 `$ INSTALL` 按钮后，卡片展开为详情视图：

```
┌──────────────────────────────────────────────────────────────────────┐
│ ← BACK                                           [CLOSE ×]           │
├──────────────────────────────────────────────────────────────────────┤
│                                                                       │
│  ┌─────┐  SKILL-001: Prompt 工程师                                   │
│  │ 🧠  │  PROMPT ENGINEERING                                         │
│  └─────┘  ★★★★☆ [4.8] · DIFF: MEDIUM · TYPE: AI-PROMPT              │
│                                                                       │
│  ═══════════════════════════════════════════════════════════════════ │
│                                                                       │
│  ## 概述                                                              │
│  掌握 Prompt 设计原理，让 AI 输出更精准、更可控...                    │
│                                                                       │
│  ## 包含内容                                                          │
│  ┌─────────────────────────────────────────────────────────────────┐ │
│  │ 📦 prompt-templates/                                            │ │
│  │ ├── content-creation.md      # 内容创作模板                     │ │
│  │ ├── code-generation.md       # 代码生成模板                     │ │
│  │ ├── data-analysis.md         # 数据分析模板                     │ │
│  │ └── chain-of-thought.md      # 思维链实战                       │ │
│  └─────────────────────────────────────────────────────────────────┘ │
│                                                                       │
│  ## 适用场景                                                          │
│  · 内容创作者：快速生成高质量文案                                     │
│  · 开发者：提升代码生成准确率                                         │
│  · 数据分析师：自动化报告生成                                         │
│                                                                       │
│  ═══════════════════════════════════════════════════════════════════ │
│                                                                       │
│  [ $ DOWNLOAD PACKAGE → ]        [ $ REQUEST CONSULTATION → ]        │
│                                                                       │
└──────────────────────────────────────────────────────────────────────┘
```

**展开动画**
- 使用 Vue Transition + FLIP 动画
- 卡片从原位置平滑扩展至全屏/模态框
- 背景添加半透明遮罩（`rgba(0,0,0,0.8)`）

**底部双按钮**
| 按钮 | 行为 |
|------|------|
| `$ DOWNLOAD PACKAGE` | 下载技能包（Prompt 模板 / 工具配置 / 教程文档） |
| `$ REQUEST CONSULTATION` | 触发咨询弹窗，引导加入微信群或预约咨询 |

### 8.8 初始技能列表（MVP）

| ID | 技能名称 | 类型 | 难度 | 描述 |
|----|----------|------|------|------|
| SKILL-001 | Prompt 工程师 | AI-PROMPT | MEDIUM | 12 套生产级 Prompt 模板，涵盖内容创作、代码生成、数据分析 |
| SKILL-002 | AI Agent 开发 | AI-AGENT | EXPERT | 从零搭建自主决策 AI Agent，集成 ClawdbotCN |
| SKILL-003 | 自动化工作流 | WORKFLOW | MEDIUM | 飞书/钉钉 + AI 自动化，日报周报一键生成 |
| SKILL-004 | 知识库搭建 | TOOL-KIT | MEDIUM | 企业私有知识库 RAG 方案，支持本地部署 |
| SKILL-005 | 代码生成加速 | AI-PROMPT | BASIC | 让 AI 写出更准确的代码，减少 Debug 时间 |
| SKILL-006 | 数据分析助手 | AI-PROMPT | MEDIUM | 自然语言转 SQL，自动生成可视化图表 |
| SKILL-007 | 会议纪要 Agent | AI-AGENT | MEDIUM | 自动录音转写 + 摘要生成 + 待办提取 |
| SKILL-008 | 企业 AI 落地咨询 | ENTERPRISE | EXPERT | 定制化企业 AI 方案设计与实施指导 |

### 8.9 数据结构

**前端数据模型**
```typescript
interface Skill {
  id: string                    // SKILL-001
  name: string                  // Prompt 工程师
  nameEn: string                // PROMPT ENGINEERING
  icon: string                  // SVG 路径或组件名
  type: 'AI-PROMPT' | 'AI-AGENT' | 'TOOL-KIT' | 'WORKFLOW' | 'ENTERPRISE'
  difficulty: 'BASIC' | 'MEDIUM' | 'EXPERT'
  rating: number                // 4.8
  installCount: number          // 128
  summary: string               // 简短描述
  description: string           // 详细描述（Markdown）
  includes: string[]            // 包含内容列表
  useCases: string[]            // 适用场景
  downloadUrl?: string          // 下载链接（可选）
  consultUrl?: string           // 咨询链接（可选）
  tags: string[]                // 搜索标签
  createdAt: string
  updatedAt: string
}
```

**配置文件**
```typescript
// src/config/skills.ts
export const skillsConfig = {
  // 技能数据（MVP 阶段可硬编码，后续迁移至后端）
  skills: Skill[],
  
  // 类型颜色映射
  typeColors: {
    'AI-PROMPT': '#9B59B6',
    'AI-AGENT': '#3498DB',
    'TOOL-KIT': '#2ECC71',
    'WORKFLOW': '#E67E22',
    'ENTERPRISE': '#F1C40F',
  },
  
  // 难度显示映射
  difficultyLabels: {
    'BASIC': { dots: '●○○○○', label: 'BASIC' },
    'MEDIUM': { dots: '●●●○○', label: 'MEDIUM' },
    'EXPERT': { dots: '●●●●●', label: 'EXPERT' },
  }
}
```

### 8.10 后续规划

**Phase 2**
- 接入后端 API，支持技能动态管理
- 用户登录后可收藏技能
- 安装次数统计功能

**Phase 3**
- 用户评分与评论系统
- 技能包付费下载（对接验证秘钥系统）
- 技能推荐算法（基于用户行为）

---

## 9. 页脚 (Footer)

```
© 2026 Tecbinai. Designed by Tecbin.
致敬：本项目基于 Moltbot & ClawdBot（参考：https://github.com/search?q=moltbot&type=repositories）
安全预警：本项目功能强大但存在一定安全风险，建议在充分了解风险后再使用。
```

---

## 10. SEO 与社交分享

### 10.1 Meta 标签配置

```html
<!-- 基础 SEO -->
<title>Tecbinai - AGI 时代的 AI 赋能枢纽</title>
<meta name="description" content="8年后端专家，拒绝 AI 焦虑，用技术加持生活，助力企业提效。ClawdbotCN 汉化版下载。">
<meta name="keywords" content="Tecbin, ClawdbotCN, AI, AGI, DeepSeek, 通义千问, 飞书, 钉钉">
<meta name="author" content="Tecbin">
<html lang="zh-CN">
```

### 10.2 Open Graph 配置

```html
<!-- Open Graph / Facebook -->
<meta property="og:type" content="website">
<meta property="og:url" content="https://www.tecbinai.com/">
<meta property="og:title" content="Tecbinai - WAITING FOR AGI, ACTING NOW">
<meta property="og:description" content="8年后端专家，拒绝 AI 焦虑。ClawdbotCN 让 AI 真正落地到工作中。">
<meta property="og:image" content="https://cdn.tecbinai.com/og-image.png">
<meta property="og:locale" content="zh_CN">
```

### 10.3 Twitter Card 配置

```html
<!-- Twitter -->
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:url" content="https://www.tecbinai.com/">
<meta name="twitter:title" content="Tecbinai - WAITING FOR AGI, ACTING NOW">
<meta name="twitter:description" content="8年后端专家，拒绝 AI 焦虑。ClawdbotCN 让 AI 真正落地到工作中。">
<meta name="twitter:image" content="https://cdn.tecbinai.com/twitter-card.png">
```

### 10.4 结构化数据 (JSON-LD)

```html
<script type="application/ld+json">
{
  "@context": "https://schema.org",
  "@type": "WebSite",
  "name": "Tecbinai",
  "url": "https://www.tecbinai.com",
  "author": {
    "@type": "Person",
    "name": "Tecbin",
    "jobTitle": "后端专家"
  },
  "description": "AGI 时代的 AI 赋能枢纽"
}
</script>
```

---

## 11. 静态资源管理

### 11.1 资源分类

| 类型 | 存储位置 | CDN |
|------|----------|-----|
| 前端构建产物 (JS/CSS) | 腾讯云服务器 | 腾讯云 CDN |
| 图片/图标/头像 | 腾讯云服务器 | 腾讯云 CDN |
| 二维码 | 腾讯云服务器 | 腾讯云 CDN |
| ClawdbotCN 安装包 | **阿里云盘** | 用户通过分享链接自行下载（不限速） |

### 11.2 CDN 配置建议

```nginx
# Nginx 静态资源缓存头
location ~* \.(js|css|png|jpg|jpeg|gif|ico|svg|woff2)$ {
    expires 30d;
    add_header Cache-Control "public, immutable";
}
```

### 11.3 图片规格

| 用途 | 尺寸 | 格式 |
|------|------|------|
| 头像 | 160×160px (2x) | WebP + PNG fallback |
| OG Image | 1200×630px | PNG |
| Twitter Card | 1200×600px | PNG |
| 收款二维码 | 300×300px | PNG |

---

## 12. 开发者清单

### 12.1 启动前准备

- [ ] 准备高清头像照片（职业感、去背景）
- [ ] 整理所有社交平台 URL，写入全局配置
- [ ] 申请 DeepSeek / 通义千问 API Key（用于文档演示）
- [ ] 准备微信支付/支付宝收款二维码
- [ ] 将 ClawdbotCN 安装包上传至阿里云盘并创建分享链接
- [ ] 配置腾讯云 CDN 加速域名
- [ ] 配置 JWT 密钥（生产环境使用强密钥）
- [ ] 配置咸鱼商品链接，获取购买页面 URL
- [ ] 设计验证秘钥生成规则（建议：`clawd-{timestamp}-{random}`）
- [ ] 准备数据库表结构并初始化

### 12.2 全局配置文件结构

```typescript
// src/config/site.ts
export const siteConfig = {
  name: 'Tecbinai',
  title: 'Tecbinai - AGI 时代的 AI 赋能枢纽',
  description: '8年后端专家，拒绝 AI 焦虑...',
  url: 'https://www.tecbinai.com',
  
  social: {
    github: 'https://github.com/tecbin',
    bilibili: 'https://space.bilibili.com/xxx',
    douyin: 'https://www.douyin.com/user/xxx',
    xiaohongshu: 'https://www.xiaohongshu.com/user/xxx',
    wechatQR: '/images/wechat-qr.png',
    wechatVideoQR: '/images/video-qr.png',
  },
  
  download: {
    // 阿里云盘分享链接，格式如 https://www.alipan.com/s/xxxxx
    clawbotcn: 'https://www.alipan.com/s/xxxxx',
  },
  
  purchase: {
    // 咸鱼购买链接
    xianyu: 'https://market.m.taobao.com/app/idleFish-F2e/IdleFishWeexPersonalPage/PersonalHome?userid=xxxxx',
  },
  
  payment: {
    wechatQR: '/images/wechat-pay.png',
    alipayQR: '/images/alipay.png',
  }
}
```

---

## 13. 附录

### 13.1 参考设计
- Apple 官网 (毛玻璃材质)
- **Linear** (暗色模式 + Bento 卡片光晕效果)
- **Raycast** (动态发光交互、极客风格)
- Vercel (极简风格)

### 13.2 不在本期范围
- 移动端专项适配
- 支付回调系统（咸鱼购买为外部链接，无需回调）
- 评论/留言系统

---

## 更新日志

| 版本 | 日期 | 变更内容 |
|------|------|----------|
| v1.0 | 2026-01-28 | 初版发布 |
| v1.1 | 2026-01-28 | 安装包存储由阿里云 OSS 改为阿里云盘（不限速） |
| v2.0 | 2026-01-28 | 新增用户登录系统、购买验证秘钥功能、产品卖点优化 |
| v2.3 | 2026-01-28 | 登录方式简化为用户名密码登录，移除第三方登录依赖 |
| v2.1 | 2026-01-28 | 安装包改为阿里云盘（不限速）；优化闲鱼购买弹窗提示；新增视觉层次规范（卡片背景/边框）；新增字体规范（JetBrains Mono 等宽字体） |
| v2.2 | 2026-01-28 | 新增 Bento Grid 动态发光效果（Glow Effect）；优化字体加载策略（ui-monospace 优先 + 子集化）；完善性能降级方案 |
| v2.3 | 2026-01-28 | 完善技能仓库页设计：新增"技能即模组"核心概念、命令行搜索交互、系统状态栏、技能卡片结构规范、详情展开视图、初始技能列表（8项） |