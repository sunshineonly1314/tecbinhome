-- ================================================
-- V6 迁移脚本：插入测试授权码
-- 供客户端开发测试使用
-- ================================================

-- 授权码规则说明：
-- test-xxx: 测试版，7天有效期，2台设备
-- clawd-xxx: 基础版，365天（1年）有效期，2台设备

-- 插入测试授权码（test 开头，expires_at=NULL，首次激活时由后端自动设置有效期）
INSERT INTO verification_keys (
    user_id,
    key_value,
    purchase_order_id,
    status,
    expires_at,
    activated_at,
    use_count,
    max_use_count,
    device_limit,
    tier,
    created_at
) VALUES (
    NULL,
    'test-1738300800000-c7d8e9f0',
    'CLIENT_DEV_TEST',
    'active',
    NULL,  -- 首次激活时由后端自动设置
    NULL,
    0,
    999,  -- 不限使用次数
    2,    -- 最多2台设备
    'basic',  -- 基础版
    NOW()
);
