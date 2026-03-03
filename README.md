# Tecbinai

> **WAITING FOR AGI, ACTING NOW.**  
> 期待 AGI，但行动在当下。

AGI 时代的 AI 赋能枢纽 —— 连接个人效率与企业生产力。

## 项目结构

```
tecbinai/
├── frontend/                 # Vue 3 前端项目
│   ├── src/
│   │   ├── components/       # 通用组件
│   │   ├── views/            # 页面
│   │   ├── stores/           # Pinia 状态管理
│   │   ├── router/           # 路由
│   │   ├── config/           # 配置
│   │   └── styles/           # 全局样式
│   ├── package.json
│   └── vite.config.ts
│
├── backend/                  # Spring Boot 后端项目
│   ├── src/main/java/com/tecbinai/
│   │   ├── controller/       # 控制器
│   │   ├── service/          # 服务层
│   │   ├── entity/           # 实体类
│   │   ├── mapper/           # MyBatis Mapper
│   │   ├── config/           # 配置类
│   │   └── security/         # 安全相关
│   ├── src/main/resources/
│   │   ├── application.yml   # 主配置
│   │   └── db/init.sql       # 数据库初始化
│   └── pom.xml
│
├── .cursor/rules/            # Cursor AI 规则
├── prd.md                    # 产品需求文档
└── README.md                 # 本文件
```

## 技术栈

### 前端
- Vue 3.4 + Vite 5
- Tailwind CSS 3
- Pinia 状态管理
- Vue Router 4

### 后端
- Spring Boot 2.7.x
- JDK 11
- MySQL 8.0
- MyBatis Plus
- Spring Security + JWT

### 基础设施
- **服务器**: 腾讯云香港 (119.28.129.215)
- **数据库**: MySQL 8.0 (Docker 容器)
- **DNS/CDN**: Cloudflare

## 快速开始

### 前端

```bash
cd frontend
npm install
npm run dev
```

访问 http://localhost:5173

### 后端

1. **数据库已部署在生产服务器**：
   - 主机: `119.28.129.215`
   - 端口: `3306`
   - 数据库: `tecbinai`
   - 用户: `root`
   - 密码: `sunbingood@123`

2. 配置 JWT 密钥环境变量：
```bash
export JWT_SECRET=your_jwt_secret
```

3. 启动服务：
```bash
cd backend
# 开发环境
mvn spring-boot:run -Dspring.profiles.active=dev

# 生产环境 (连接远程数据库)
mvn spring-boot:run -Dspring.profiles.active=prod
```

API 地址 http://localhost:8080/api

### 数据库连接

**JDBC 连接字符串 (生产环境):**
```
jdbc:mysql://119.28.129.215:3306/tecbinai?useUnicode=true&characterEncoding=utf8mb4&useSSL=false&serverTimezone=Asia/Shanghai
```

**测试连接:**
```bash
mysql -h 119.28.129.215 -P 3306 -uroot -p'sunbingood@123' tecbinai
```

## 功能特性

- 🎨 **暗色/亮色主题切换** - 自动跟随系统或手动切换
- ✨ **Bento Grid 动态光晕** - 鼠标跟随光晕效果
- 🔐 **微信/支付宝扫码登录** - 第三方快捷登录
- 🔑 **验证秘钥管理** - 购买后在个人中心查看
- 📦 **阿里云盘下载** - 不限速下载安装包

## 安全预警

⚠️ 本项目非常强大，但也存在一定安全风险。强烈建议在充分了解风险后再使用。

本项目基于 Moltbot & ClawdBot 的思想与实践演进，向开源社区致敬与学习参考。

参考：https://github.com/search?q=moltbot&type=repositories

## 许可证

MIT License

---

© 2026 Tecbinai. Designed by Tecbin.
