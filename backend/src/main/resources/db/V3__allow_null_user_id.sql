-- V3: 允许 verification_keys 表的 user_id 为空（支持预生成卡密）
-- 执行前请先备份数据

-- 1. 移除外键约束
ALTER TABLE verification_keys DROP FOREIGN KEY verification_keys_ibfk_1;

-- 2. 修改 user_id 允许为空
ALTER TABLE verification_keys MODIFY COLUMN user_id BIGINT NULL COMMENT '用户 ID（未激活时为空）';

-- 3. 添加激活时间字段
ALTER TABLE verification_keys ADD COLUMN activated_at TIMESTAMP NULL COMMENT '激活时间' AFTER expires_at;

-- 4. 重新添加外键约束（允许 NULL）
ALTER TABLE verification_keys ADD CONSTRAINT fk_verification_keys_user_id 
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL;
