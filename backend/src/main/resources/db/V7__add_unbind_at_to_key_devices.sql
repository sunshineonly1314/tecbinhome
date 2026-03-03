-- V7: 为 key_devices 表添加解绑时间字段（用于冷却期计算）
-- 执行时间: 2026-02-03

-- 添加 unbind_at 字段
ALTER TABLE key_devices 
ADD COLUMN unbind_at DATETIME DEFAULT NULL COMMENT '解绑时间（用于计算24小时冷却期）';

-- 为已解绑的设备设置解绑时间为最后活跃时间（兼容历史数据）
UPDATE key_devices 
SET unbind_at = last_active_at 
WHERE is_active = FALSE AND unbind_at IS NULL;

-- 添加索引优化冷却期查询
CREATE INDEX idx_key_devices_unbind ON key_devices(key_id, is_active, unbind_at);
