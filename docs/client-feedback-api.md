# ClawdBot 客户端反馈 API 文档

> 最后更新：2026-02-04  
> 文档版本：v1.0

---

## 1. 概述

本文档描述 ClawdBot 客户端反馈系统的服务端 API 接口规范。该接口用于接收来自 ClawdBot 桌面客户端的用户反馈数据。

### 1.1 数据流向

```
用户提交反馈
    │
    ▼
┌─────────────────────────────────┐
│  Gateway API (feedback.submit)  │
└─────────────────────────────────┘
    │
    ├──────────────────────────────────┐
    ▼                                  ▼
┌──────────────────────┐    ┌──────────────────────────────────┐
│ 本地存储 (备份)       │    │ 远程服务器 (Tecbinai)             │
│ ~/.clawdbot/feedback │    │ https://www.tecbinai.com/api/    │
│ ├── feedback.jsonl   │    │ api/v1/feedback/submit           │
│ └── pending-sync.json│    └──────────────────────────────────┘
└──────────────────────┘
```

### 1.2 特性

| 特性 | 说明 |
|------|------|
| 本地备份 | 所有反馈先存本地 JSONL |
| 同步上传 | 实时发送到远程服务器 |
| 离线队列 | 失败时加入 pending-sync.json |
| 设备绑定 | 附带 deviceId 关联用户 |
| 超时控制 | 30秒超时防止阻塞 |
| 去重处理 | 根据 clientId 自动去重 |

---

## 2. API 接口

### 2.1 提交反馈

| 项目 | 内容 |
|------|------|
| 路径 | `POST /api/api/v1/feedback/submit` |
| 完整地址 | `https://www.tecbinai.com/api/api/v1/feedback/submit` |
| Content-Type | `application/json` |
| 超时时间 | 建议 30 秒 |

#### 请求体

```json
{
  "id": "fb-lxyz123-abc456",
  "deviceId": "用户设备ID",
  "type": "suggestion",
  "content": "反馈内容",
  "contact": "联系方式（可选）",
  "attachments": ["base64图片数据..."],
  "context": {
    "version": "1.0.0",
    "platform": "Win32",
    "page": "chat",
    "userAgent": "...",
    "timestamp": "2026-02-04T01:30:00.000Z"
  },
  "createdAt": "2026-02-04T01:30:00.000Z"
}
```

#### 字段说明

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `id` | string | 是 | 客户端生成的反馈 ID，格式: `fb-{random}-{random}` |
| `deviceId` | string | 是 | 设备 ID，用于关联用户设备 |
| `type` | string | 是 | 反馈类型：`suggestion`(建议) 或 `bug`(问题) |
| `content` | string | 是 | 反馈内容，最大 5000 字 |
| `contact` | string | 否 | 联系方式，最大 200 字 |
| `attachments` | array | 否 | Base64 编码的图片数组，最多 5 张 |
| `context` | object | 否 | 上下文信息 |
| `context.version` | string | 否 | ClawdBot 版本号 |
| `context.platform` | string | 否 | 操作系统平台 |
| `context.page` | string | 否 | 来源页面 |
| `context.userAgent` | string | 否 | User Agent |
| `context.timestamp` | string | 否 | 客户端时间戳 (ISO 8601) |
| `createdAt` | string | 否 | 客户端创建时间 (ISO 8601) |

#### 响应体

**成功响应 (HTTP 200)**：

```json
{
  "success": true,
  "feedbackId": "123",
  "message": "反馈提交成功"
}
```

**重复提交响应 (HTTP 200)**：

```json
{
  "success": true,
  "feedbackId": "fb-lxyz123-abc456",
  "message": "反馈已接收（重复提交）"
}
```

**失败响应 (HTTP 400/500)**：

```json
{
  "success": false,
  "feedbackId": null,
  "message": "服务器内部错误，请稍后重试"
}
```

#### 响应字段说明

| 字段 | 类型 | 说明 |
|------|------|------|
| `success` | boolean | 是否成功 |
| `feedbackId` | string | 服务端生成的反馈 ID（或重复提交时返回 clientId） |
| `message` | string | 响应消息 |

---

### 2.2 健康检查

| 项目 | 内容 |
|------|------|
| 路径 | `GET /api/api/v1/feedback/health` |
| 用途 | 检测服务是否可用 |

#### 响应

```json
{
  "success": true,
  "message": "服务正常"
}
```

---

## 3. 数据库结构

### 3.1 client_feedback 表

```sql
CREATE TABLE client_feedback (
  id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '服务端自增ID',
  client_id VARCHAR(64) NOT NULL COMMENT '客户端生成的反馈ID',
  device_id VARCHAR(128) NOT NULL COMMENT '设备ID',
  type ENUM('suggestion', 'bug') NOT NULL DEFAULT 'suggestion' COMMENT '反馈类型',
  content TEXT NOT NULL COMMENT '反馈内容',
  contact VARCHAR(200) COMMENT '联系方式',
  attachments MEDIUMTEXT COMMENT '附件JSON数组（Base64图片）',
  app_version VARCHAR(20) COMMENT 'ClawdBot版本号',
  platform VARCHAR(50) COMMENT '操作系统平台',
  page VARCHAR(50) COMMENT '来源页面',
  user_agent VARCHAR(512) COMMENT 'User Agent',
  ip_address VARCHAR(64) COMMENT 'IP地址',
  status ENUM('pending', 'processed', 'ignored') DEFAULT 'pending' COMMENT '状态',
  admin_note TEXT COMMENT '管理员备注',
  client_created_at TIMESTAMP COMMENT '客户端创建时间',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '服务端创建时间',
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  
  UNIQUE KEY uk_client_id (client_id),
  INDEX idx_device_id (device_id),
  INDEX idx_type (type),
  INDEX idx_status (status),
  INDEX idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

---

## 4. 后端文件清单

| 文件路径 | 说明 |
|----------|------|
| `backend/.../controller/ClientFeedbackController.java` | 客户端反馈 Controller |
| `backend/.../service/ClientFeedbackService.java` | 客户端反馈 Service |
| `backend/.../entity/ClientFeedback.java` | 客户端反馈实体 |
| `backend/.../mapper/ClientFeedbackMapper.java` | 客户端反馈 Mapper |
| `backend/.../dto/ClientFeedbackRequest.java` | 请求 DTO |
| `backend/.../dto/ClientFeedbackContext.java` | 上下文 DTO |
| `backend/.../dto/ClientFeedbackResponse.java` | 响应 DTO |
| `backend/.../resources/db/V8__add_client_feedback_table.sql` | 数据库迁移脚本 |

---

## 5. 客户端集成示例

### TypeScript 示例

```typescript
interface FeedbackSubmitRequest {
  id: string;
  deviceId: string;
  type: 'suggestion' | 'bug';
  content: string;
  contact?: string;
  attachments?: string[];
  context?: {
    version?: string;
    platform?: string;
    page?: string;
    userAgent?: string;
    timestamp?: string;
  };
  createdAt?: string;
}

interface FeedbackSubmitResponse {
  success: boolean;
  feedbackId: string | null;
  message: string;
}

async function submitFeedback(feedback: FeedbackSubmitRequest): Promise<FeedbackSubmitResponse> {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), 30000);
  
  try {
    const response = await fetch('https://www.tecbinai.com/api/api/v1/feedback/submit', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
      },
      body: JSON.stringify(feedback),
      signal: controller.signal,
    });
    
    clearTimeout(timeoutId);
    return await response.json();
  } catch (error) {
    clearTimeout(timeoutId);
    throw error;
  }
}

// 使用示例
const result = await submitFeedback({
  id: `fb-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`,
  deviceId: 'device-abc123',
  type: 'suggestion',
  content: '希望增加深色模式',
  context: {
    version: '1.0.0',
    platform: 'Win32',
    page: 'settings',
    timestamp: new Date().toISOString(),
  },
  createdAt: new Date().toISOString(),
});
```

---

## 6. 注意事项

1. **去重机制**：服务端会根据 `clientId` 自动去重，重复提交不会创建新记录
2. **附件大小**：Base64 图片数据较大，建议客户端压缩后上传
3. **超时处理**：客户端应设置 30 秒超时，超时后将反馈加入本地离线队列
4. **离线队列**：客户端应实现离线队列机制，网络恢复后自动重试
5. **设备绑定**：`deviceId` 用于关联同一设备的反馈，便于后续分析

---

## 更新日志

| 日期 | 版本 | 变更内容 |
|------|------|----------|
| 2026-02-04 | v1.0 | 初版文档 |
