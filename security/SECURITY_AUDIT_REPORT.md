# TecbinAI 安全审计报告

**审计日期**: 2026-03-02
**审计范围**: 代码静态分析 + 服务器配置审查
**审计目标**: www.obplugins.cn (90服务器: 121.43.61.90, 253服务器: 106.15.198.253)

---

## 执行摘要

| 级别 | 数量 | 说明 |
|------|------|------|
| **P0 紧急** | 3 | 需立即修复，存在被攻击风险 |
| **P1 高危** | 5 | 需一周内修复 |
| **P2 中危** | 5 | 需一月内修复 |
| **P3 低危** | 3 | 建议优化 |

**总体评价**: 应用层安全基础较好（参数化查询、JWT认证、速率限制），但存在**凭据管理严重问题**和**服务器层面加固不足**。

---

## P0 紧急问题（立即修复）

### 1. 密码已在聊天中泄露

**风险**: 两台服务器的 root 密码 `sunbingood@123` 已在对话中明文暴露。

**影响**: 任何看到此对话的人可直接登录服务器获取 root 权限。

**修复**: **立即更改两台服务器的 root 密码**
```bash
# 90 服务器
ssh root@121.43.61.90
passwd root

# 253 服务器
ssh root@106.15.198.253
passwd root
```

---

### 2. 数据库密码硬编码在多个 Python 脚本中

**文件**（部分列表）:
- `generate_test_keys.py`
- `deploy_log_report.py`
- `deploy_now.py`
- `scripts/check_feedback.py`
- `scripts/create_purchase_plans.py`
- `capability-cards/copy_data_to_253.py`
- `test_support_api.py`

**问题**: MySQL 密码 `sunbingood@123` 明文写在代码中，部分可能已提交到 Git 历史。

**修复**:
1. 所有脚本改为从 `.server-config` 读取（已有 `server_config.py` 模块）
2. 使用 `git filter-branch` 或 BFG 清除 Git 历史中的密码
3. 更换数据库密码

---

### 3. 管理密钥使用弱默认值且部分硬编码

**文件**: `application.yml`, `LicenseController.java`, `AdminController.java`

| 密钥 | 当前值 | 风险 |
|------|--------|------|
| JWT_SECRET | `tecbinai-secret-key-please-change-in-production-2026` | 可伪造任意用户 Token |
| ADMIN_SECRET | `clawd112233` | 可生成正式激活码 |
| ADMIN_OPS_SECRET | `clawd123123` | 可封禁/解绑激活码 |
| ADMIN_KEY (License) | `tecbinai_admin_2024` (硬编码) | 可管理所有通知 |
| UPDATE_ADMIN_TOKEN | `tecbinai_update_admin_2026` | 可管理更新发布 |

**特别严重**: `LicenseController.java:38` 中 ADMIN_KEY 是 `private static final` 硬编码，**无法通过环境变量覆盖**。

**修复**: 运行 `security/04_change_passwords.sh` 生成新密钥，然后更新到服务器环境变量。

---

## P1 高危问题（一周内修复）

### 4. SSH 使用 root 账户 + 密码认证 + 默认端口

**问题**: 两台服务器都用 root 账户通过密码在端口 22 登录，是暴力破解的首选目标。

**修复**: 运行 `security/02_server_hardening.sh`
- 创建普通管理员用户
- 禁用 root 远程登录
- 改用 SSH 密钥认证
- 修改为非标准端口

---

### 5. 253 服务器 Nginx 缺少安全配置

**文件**: `deploy/nginx-253.conf`

**问题**:
- 无 `server_tokens off`（暴露 Nginx 版本）
- 无安全 Headers（X-Frame-Options, HSTS 等）
- 无速率限制
- 无 Actuator 拦截
- 无隐藏文件(.env/.git)拦截
- API 无超时限制

**修复**: 参考 `security/03_nginx_hardening.conf` 更新配置。

---

### 6. Admin 接口未启用 IP 白名单

**文件**: `deploy/nginx-90-merged.conf:283-299`

**问题**: Admin 管理接口（生成激活码、封禁、解绑）对所有 IP 开放，仅靠 Header 中的简单密钥保护。

```nginx
location /api/admin/ {
    # TODO: Uncomment and set your admin IPs for IP whitelist
    # allow 你的办公IP;
    # deny all;
```

**修复**: 取消注释并设置你的固定 IP。

---

### 7. Admin 运营接口绕过 Spring Security 认证

**文件**: `SecurityConfig.java:68-71`

```java
.antMatchers("/admin/web-generate-clawd-keys").permitAll()
.antMatchers("/admin/web-generate-test-keys").permitAll()
.antMatchers("/admin/revoke-key").permitAll()
.antMatchers("/admin/reset-device").permitAll()
```

**问题**: 这 4 个关键管理接口标记为 `permitAll()`，绕过了 JWT 认证，仅靠 adminSecret 参数保护。如果密钥泄露，攻击者可以：
- 无限生成激活码
- 封禁任意用户
- 重置任意设备

**修复**: 改为 `.authenticated()`，同时在 Controller 中保留 adminSecret 校验（双重验证）。

---

### 8. 防火墙/Fail2ban 未部署

**问题**:
- fail2ban 配置文件已写好（`deploy/fail2ban-nginx.conf`）但全部被注释，未实际部署
- 未确认 UFW/iptables 防火墙状态

**修复**: 运行 `security/02_server_hardening.sh` 一键部署。

---

## P2 中危问题（一月内修复）

### 9. JWT Token 有效期过长（24小时）

**文件**: `application.yml:79`

**问题**: Token 被窃取后有 24 小时的攻击窗口，且没有 Refresh Token 机制（无法主动废止）。

**建议**:
- Access Token 缩短至 30-60 分钟
- 实现 Refresh Token 机制
- 考虑添加 Token 黑名单

---

### 10. CORS 允许所有 Headers

**文件**: `SecurityConfig.java:130`

```java
configuration.setAllowedHeaders(List.of("*"));
```

**建议**: 明确指定允许的 Headers：`Authorization, Content-Type, Accept, X-Admin-Key, X-Admin-Secret`

---

### 11. Spring Boot 2.7.18 版本较旧

**文件**: `pom.xml`

**问题**: Spring Boot 2.7 已接近 EOL，存在已知 CVE。

**建议**: 升级至 Spring Boot 3.2+（需要 Java 17）

---

### 12. 错误消息泄露异常信息

**文件**: `AdminController.java:208`, `LicenseController.java:431`

```java
return Result.fail("生成失败: " + e.getMessage());
return Result.fail(500, "新增失败: " + e.getMessage());
```

**建议**: 生产环境返回通用错误消息，异常详情只写日志。

---

### 13. 253 服务器 Binary Token 较弱

**文件**: `nginx-253.conf:7`

```nginx
if ($http_authorization != "Bearer clawdbotCN778") {
```

**问题**: 下载认证 Token `clawdbotCN778` 太短，且硬编码在 Nginx 配置中。

**建议**: 使用更长的随机 Token，或实现基于签名的认证。

---

## P3 低危问题（建议优化）

### 14. 缺少 Content-Security-Policy Header

**文件**: `nginx-90-merged.conf`

**建议**: 添加 CSP Header 防止 XSS：
```nginx
add_header Content-Security-Policy "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'" always;
```

### 15. Base64 图片上传校验不完整

**文件**: `LogReportController.java:56-73`

**问题**: 仅检查 `data:image/` 前缀和估算大小，未验证实际图片 Magic Number。

### 16. 日志中可能记录敏感信息

**问题**: 虽然 License Key 已屏蔽，但 Admin Secret 出现在 query string 中可能被 Nginx access log 记录。

**建议**: 全部使用 Header 传递密钥（已部分实现），弃用 query param 方式。

---

## 安全亮点（做得好的方面）

| 项目 | 说明 |
|------|------|
| SQL 注入防护 | MyBatis Plus LambdaQueryWrapper 全程参数化 |
| 密码加密 | BCrypt 哈希存储 |
| 暴力破解防护 | 登录 3 次失败锁定 30 分钟 |
| 三维限流 | IP + Key + DeviceId 多维度限流 |
| RSA 签名验证 | License 验证使用 RSA 签名 |
| Nonce 防重放 | 请求携带 nonce 防止重放攻击 |
| 90 服务器 Nginx | 安全 Headers 齐全、速率限制完善 |
| Actuator 屏蔽 | Nginx + Spring Security 双重屏蔽 |
| 隐藏文件拦截 | .git/.env 等已在 Nginx 层拦截 |
| 生产环境配置 | 禁用 SQL 日志、错误堆栈 |

---

## 修复优先级路线图

### 第一阶段：今天（P0）
1. **更换两台服务器的 root 密码**
2. 运行 `security/04_change_passwords.sh` 生成新密钥
3. 更新服务器环境变量，重启应用

### 第二阶段：本周（P1）
4. 在两台服务器运行 `security/01_server_security_check.sh` 了解现状
5. 在两台服务器运行 `security/02_server_hardening.sh` 加固 SSH/防火墙/fail2ban
6. 更新 253 服务器 Nginx 配置（参考 `security/03_nginx_hardening.conf`）
7. 启用 Admin 接口 IP 白名单
8. 修改 SecurityConfig.java 中 admin 运营接口为 `.authenticated()`

### 第三阶段：本月（P2）
9. 实现 Refresh Token 机制，缩短 JWT 有效期
10. 修复 CORS 配置
11. 规划 Spring Boot 3.x 升级
12. 清理 Git 历史中的硬编码密码

### 第四阶段：持续改进（P3）
13. 添加 CSP Header
14. 完善图片上传校验
15. 日志脱敏优化

---

## 安全加固工具清单

```
security/
├── 01_server_security_check.sh   # 安全检查（只读，不修改）
├── 02_server_hardening.sh        # 一键加固（SSH/防火墙/fail2ban）
├── 03_nginx_hardening.conf       # Nginx 安全配置补丁
├── 04_change_passwords.sh        # 密钥生成和更换指南
└── SECURITY_AUDIT_REPORT.md      # 本报告
```

**使用方法**:
```bash
# 1. 先检查（不修改任何配置）
scp security/01_server_security_check.sh root@121.43.61.90:/tmp/
ssh root@121.43.61.90 "bash /tmp/01_server_security_check.sh"

# 2. 再加固（会修改配置，交互式确认）
scp security/02_server_hardening.sh root@121.43.61.90:/tmp/
ssh root@121.43.61.90 "bash /tmp/02_server_hardening.sh"

# 3. 在本地生成新密钥
bash security/04_change_passwords.sh
```

---

*报告由 Claude Code 安全审计工具生成*
