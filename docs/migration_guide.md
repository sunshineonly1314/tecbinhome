# 服务器迁移方案文档

## 一、架构设计

### 双地域部署架构
```
                    DNS 智能解析
                         |
         +---------------+---------------+
         |                               |
    国内用户                          海外用户
         |                               |
         v                               v
   华北服务器(主)                    香港服务器(从)
         |                               |
         +--------> 数据同步 <-----------+
```

## 二、数据库同步方案

### 方案 A：MySQL 主从复制（单向同步）

#### 华北服务器（主库）配置
```ini
# /etc/my.cnf
[mysqld]
server-id=1
log-bin=mysql-bin
binlog-do-db=your_database
binlog_format=ROW
```

#### 香港服务器（从库）配置
```ini
# /etc/my.cnf
[mysqld]
server-id=2
relay-log=relay-bin
read_only=1  # 只读模式
```

#### 建立主从关系
```sql
-- 在华北主库创建同步账号
CREATE USER 'repl'@'%' IDENTIFIED BY 'password';
GRANT REPLICATION SLAVE ON *.* TO 'repl'@'%';
FLUSH PRIVILEGES;

-- 查看主库状态
SHOW MASTER STATUS;

-- 在香港从库配置
CHANGE MASTER TO
  MASTER_HOST='华北服务器IP',
  MASTER_USER='repl',
  MASTER_PASSWORD='<replication-password>',
  MASTER_LOG_FILE='mysql-bin.000001',
  MASTER_LOG_POS=154;

-- 启动同步
START SLAVE;

-- 检查同步状态
SHOW SLAVE STATUS\G
```

### 方案 B：阿里云 DTS（推荐，简单可靠）
```python
# 在阿里云控制台配置 DTS 任务
# 源库：香港 RDS
# 目标库：华北 RDS
# 同步类型：全量+增量
# 同步对象：选择需要同步的表
```

## 三、应用迁移步骤

### 1. 环境准备
```bash
# 华北服务器安装依赖
sudo apt update
sudo apt install python3 python3-pip nginx mysql-client redis-server

# 克隆代码
cd /opt
git clone <your-repo-url> tecbinaihome
cd tecbinaihome

# 安装 Python 依赖
pip3 install -r requirements.txt
```

### 2. 配置文件修改
```python
# config.py 或环境变量
DATABASE_CONFIG = {
    'huabei': {  # 华北主库
        'host': 'huabei-db.mysql.rds.aliyuncs.com',
        'port': 3306,
        'user': 'admin',
        'password': 'xxx',
        'database': 'your_db'
    },
    'hongkong': {  # 香港从库（可选，用于海外只读）
        'host': 'hongkong-db.mysql.rds.aliyuncs.com',
        'port': 3306,
        'user': 'admin',
        'password': 'xxx',
        'database': 'your_db'
    }
}

# 根据请求来源选择数据库
def get_db_connection():
    region = get_user_region()  # 根据 IP 判断地域
    if region == 'china':
        return DATABASE_CONFIG['huabei']
    else:
        return DATABASE_CONFIG['hongkong']
```

### 3. 数据全量迁移
```bash
#!/bin/bash
# migration.sh

# 从香港导出数据
mysqldump -h hongkong-db.mysql.rds.aliyuncs.com \
  -u admin -p \
  --databases your_db \
  --single-transaction \
  --master-data=2 \
  --flush-logs > backup_$(date +%Y%m%d).sql

# 导入华北数据库
mysql -h huabei-db.mysql.rds.aliyuncs.com \
  -u admin -p < backup_$(date +%Y%m%d).sql

# 验证数据一致性
mysql -h huabei-db.mysql.rds.aliyuncs.com -u admin -p -e \
  "SELECT COUNT(*) FROM your_db.your_table;"
```

### 4. 设置增量同步
参考上述 MySQL 主从复制配置

### 5. 应用启动脚本
```bash
#!/bin/bash
# start_huabei.sh

cd /opt/tecbinaihome

# 设置环境变量
export REGION=huabei
export DB_HOST=huabei-db.mysql.rds.aliyuncs.com

# 启动应用（根据你的实际启动方式）
gunicorn -w 4 -b 0.0.0.0:8000 app:app
# 或
python3 main.py
```

## 四、DNS 智能解析配置

### 阿里云 DNS 配置
```
记录类型: A
主机记录: @（或 www）
解析线路:
  - 默认 → 华北服务器 IP
  - 境外 → 香港服务器 IP
TTL: 600
```

### Cloudflare 配置（如果用 CF）
```javascript
// Workers 脚本实现智能路由
addEventListener('fetch', event => {
  event.respondWith(handleRequest(event.request))
})

async function handleRequest(request) {
  const country = request.headers.get('CF-IPCountry')

  // 国内用户访问华北
  if (country === 'CN') {
    return fetch('https://huabei-server.com' + new URL(request.url).pathname)
  }

  // 海外用户访问香港
  return fetch('https://hongkong-server.com' + new URL(request.url).pathname)
}
```

## 五、灰度切换策略

### 第一阶段：10% 流量测试（1-3天）
```nginx
# Nginx 配置
upstream backend {
    server huabei-server.com weight=10;
    server hongkong-server.com weight=90;
}
```

### 第二阶段：50% 流量（3-7天）
```nginx
upstream backend {
    server huabei-server.com weight=50;
    server hongkong-server.com weight=50;
}
```

### 第三阶段：100% 切换
```nginx
upstream backend {
    server huabei-server.com weight=100;
    server hongkong-server.com weight=0 backup;
}
```

## 六、监控与回滚

### 监控指标
```python
# 监控脚本 monitor.py
import requests
import time

def check_health():
    endpoints = [
        'https://huabei-server.com/health',
        'https://hongkong-server.com/health'
    ]

    for endpoint in endpoints:
        try:
            resp = requests.get(endpoint, timeout=5)
            print(f"{endpoint}: {resp.status_code} - {resp.elapsed.total_seconds()}s")
        except Exception as e:
            print(f"{endpoint}: ERROR - {e}")
            # 发送告警

while True:
    check_health()
    time.sleep(60)
```

### 快速回滚方案
```bash
# 如果华北出问题，立即切回香港
# 方式1：修改 DNS（需要等待 TTL）
# 方式2：修改 Nginx 配置（秒级生效）
# 方式3：停止华北服务器（流量自动转香港）
```

## 七、数据一致性保证

### 同步延迟监控
```sql
-- 检查主从延迟
SHOW SLAVE STATUS\G

-- 关注这两个字段：
-- Seconds_Behind_Master: 延迟秒数（应该接近0）
-- Slave_IO_Running: Yes
-- Slave_SQL_Running: Yes
```

### 双写保险机制（可选）
```python
# 关键操作双写
def create_order(order_data):
    # 写入华北主库
    huabei_db.insert(order_data)

    try:
        # 异步写入香港库（保险）
        async_write_to_hongkong(order_data)
    except:
        log_error("香港库写入失败")

    return success
```

## 八、成本评估

| 项目 | 华北新增成本 | 说明 |
|-----|------------|------|
| 服务器 | ¥200-500/月 | ECS 2核4G |
| 数据库 | ¥300-800/月 | RDS MySQL |
| 带宽 | ¥100-300/月 | 按量付费 |
| **总计** | **¥600-1600/月** | 根据配置浮动 |

## 九、风险与应对

### 风险1：数据同步延迟
- **应对**：使用阿里云 DTS，延迟通常 <1秒
- **降级**：延迟过大时，让国内用户临时访问香港

### 风险2：双地域数据不一致
- **应对**：
  - 只有华北可写，香港只读
  - 或使用分布式事务（成本高）

### 风险3：迁移过程中断服务
- **应对**：
  - 选择凌晨低峰期操作
  - 先同步数据，最后切流量（停机时间<5分钟）

## 十、时间规划

| 阶段 | 时间 | 任务 |
|-----|------|------|
| 准备 | Day 1-2 | 购买服务器、配置环境 |
| 数据同步 | Day 3 | 全量数据迁移+增量同步 |
| 测试 | Day 4-5 | 功能测试、压力测试 |
| 灰度切换 | Day 6-12 | 10%→50%→100% |
| 稳定观察 | Day 13-20 | 监控数据一致性 |

## 十一、执行检查清单

### 迁移前
- [ ] 备份香港数据库
- [ ] 华北环境搭建完成
- [ ] 数据同步配置测试通过
- [ ] DNS 配置准备好
- [ ] 监控告警配置完成

### 迁移中
- [ ] 数据全量同步完成
- [ ] 增量同步延迟 <5秒
- [ ] 应用启动正常
- [ ] 健康检查通过
- [ ] 灰度流量切换

### 迁移后
- [ ] 国内访问速度提升确认
- [ ] 海外访问正常确认
- [ ] 数据一致性检查
- [ ] 7天稳定性观察
- [ ] 回滚方案演练

---

## 联系与支持
- 遇到问题随时联系
- 建议先在测试环境完整演练一遍
