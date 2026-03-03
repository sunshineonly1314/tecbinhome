# Tecbinai 项目工具配置指南

## 已配置的 Claude Skills

### 1. frontend-design (前端设计)
**用途**：创建高质量、独特的前端界面，避免通用 AI 风格

**触发场景**：
- 创建 Vue 组件
- 设计页面布局
- 实现 Bento Grid 效果
- 添加动画和交互

**关键能力**：
- 大胆的美学方向选择
- 独特的字体和配色方案
- 动态光晕效果实现
- 毛玻璃材质设计

### 2. webapp-testing (Web 应用测试)
**用途**：使用 Playwright 测试本地 Web 应用

**触发场景**：
- 验证前端功能
- 调试 UI 行为
- 截取浏览器截图
- 查看浏览器日志

**使用方式**：
```bash
# 启动服务器并运行测试
python scripts/with_server.py --server "npm run dev" --port 5173 -- python test_script.py
```

---

## 已配置的 MCP 工具

### cursor-ide-browser
**用途**：在 IDE 内直接操作浏览器，进行前端开发和测试

**核心功能**：
| 工具 | 说明 |
|------|------|
| browser_navigate | 导航到指定 URL |
| browser_lock | 锁定浏览器进行交互 |
| browser_snapshot | 获取页面快照 |
| browser_click | 点击元素 |
| browser_fill | 填充表单 |
| browser_type | 输入文本 |
| browser_scroll | 滚动页面 |
| browser_tabs | 管理标签页 |
| browser_unlock | 解锁浏览器 |

**使用流程**：
```
1. browser_navigate("http://localhost:5173")
2. browser_lock()
3. browser_snapshot()  -- 查看页面结构
4. browser_click/fill/type  -- 执行交互
5. browser_unlock()  -- 完成后解锁
```

---

## 推荐安装的额外工具

### VS Code / Cursor 扩展
```json
{
  "recommendations": [
    "Vue.volar",                    // Vue 3 官方扩展
    "dbaeumer.vscode-eslint",       // ESLint
    "esbenp.prettier-vscode",       // Prettier
    "bradlc.vscode-tailwindcss",    // Tailwind CSS 智能提示
    "antfu.iconify",                // 图标预览
    "formulahendry.auto-rename-tag" // 自动重命名标签
  ]
}
```

### Node.js 依赖
```bash
# 前端项目初始化
npm create vite@latest frontend -- --template vue-ts
cd frontend
npm install

# 核心依赖
npm install vue-router@4 pinia axios
npm install -D tailwindcss postcss autoprefixer
npm install -D @types/node

# UI 相关
npm install @vueuse/core  # Vue 组合式 API 工具
```

### Java / Spring Boot 依赖
```xml
<!-- pom.xml -->
<dependencies>
    <!-- Spring Boot Starter -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    
    <!-- Spring Security -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    
    <!-- JWT -->
    <dependency>
        <groupId>io.jsonwebtoken</groupId>
        <artifactId>jjwt-api</artifactId>
        <version>0.11.5</version>
    </dependency>
    
    <!-- MySQL -->
    <dependency>
        <groupId>mysql</groupId>
        <artifactId>mysql-connector-java</artifactId>
        <scope>runtime</scope>
    </dependency>
    
    <!-- MyBatis Plus -->
    <dependency>
        <groupId>com.baomidou</groupId>
        <artifactId>mybatis-plus-boot-starter</artifactId>
        <version>3.5.3</version>
    </dependency>
</dependencies>
```

### Python 测试依赖
```bash
pip install playwright
playwright install chromium
```

---

## 项目结构规划

```
tecbinaihome/
├── frontend/                 # Vue 3 前端
│   ├── src/
│   │   ├── components/       # 通用组件
│   │   │   ├── BentoCard.vue
│   │   │   ├── GlassPanel.vue
│   │   │   ├── Terminal.vue
│   │   │   └── ThemeToggle.vue
│   │   ├── views/            # 页面
│   │   │   ├── Home.vue
│   │   │   ├── Tutorial.vue
│   │   │   ├── Skills.vue
│   │   │   ├── Login.vue
│   │   │   └── Profile.vue
│   │   ├── stores/           # Pinia 状态
│   │   │   ├── theme.ts
│   │   │   └── user.ts
│   │   ├── config/           # 配置
│   │   │   └── site.ts
│   │   └── styles/           # 全局样式
│   │       └── globals.css
│   └── package.json
│
├── backend/                  # Spring Boot 后端
│   ├── src/main/java/com/tecbinai/
│   │   ├── controller/
│   │   ├── service/
│   │   ├── mapper/
│   │   ├── entity/
│   │   ├── config/
│   │   └── security/
│   └── pom.xml
│
├── tests/                    # Playwright 测试
│   └── e2e/
│
├── .cursor/
│   └── rules/                # Cursor 规则
│       ├── project.mdc
│       ├── frontend-design.mdc
│       └── testing.mdc
│
├── prd.md                    # 产品需求文档
├── .server-config            # 服务器配置（敏感）
├── .gitignore
└── TOOLS_SETUP.md            # 本文件
```

---

## 快速开始

### 1. 初始化前端项目
```bash
cd d:\codeknowledge\tecbinaihome
npm create vite@latest frontend -- --template vue-ts
cd frontend
npm install
npm install vue-router@4 pinia axios @vueuse/core
npm install -D tailwindcss postcss autoprefixer
npx tailwindcss init -p
npm run dev
```

### 2. 初始化后端项目
访问 https://start.spring.io/ 生成项目，选择：
- Spring Boot 2.7.x
- Java 11
- Dependencies: Web, Security, MySQL Driver, Lombok

### 3. 运行测试
```bash
# 使用 MCP 浏览器测试
# 在 Cursor 中调用 cursor-ide-browser 工具

# 或使用 Playwright
cd tests
python -m playwright install
python test_home.py
```

---

## 注意事项

1. **敏感信息**：`.server-config` 包含服务器密码，已加入 `.gitignore`
2. **字体加载**：JetBrains Mono 需要子集化，减少加载体积
3. **第三方登录**：需要申请微信/支付宝开放平台账号
4. **部署**：使用 Nginx 反向代理，前端静态资源 + 后端 API
