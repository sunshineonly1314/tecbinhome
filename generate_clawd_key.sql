-- 生成一个clawd开头的激活码
-- 用户：冯继峰
-- 有效期：1年（从首次激活开始计算）
-- 备注：热心赠送 冯继峰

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
    revoke_reason,
    created_at
) VALUES (
    NULL,  -- 无用户ID（赠送）
    CONCAT('clawd-', UNIX_TIMESTAMP(), '-fengjifeng'),  -- 生成唯一激活码
    '热心赠送-冯继峰',  -- 订单号字段用作备注
    'active',  -- 激活状态
    NULL,  -- 过期时间为空，首次激活时自动设置为激活时间+365天
    NULL,  -- 激活时间为空，首次激活时自动设置
    0,  -- 使用次数
    9999,  -- 最大使用次数
    1,  -- 单设备限制
    'basic',  -- 基础版
    NULL,  -- 无撤销原因
    NOW()  -- 创建时间
);

-- 查询刚生成的激活码
SELECT
    id,
    key_value,
    purchase_order_id AS '备注',
    status AS '状态',
    expires_at AS '过期时间',
    device_limit AS '设备数',
    tier AS '等级',
    created_at AS '创建时间'
FROM verification_keys
WHERE key_value LIKE 'clawd-%fengjifeng'
ORDER BY created_at DESC
LIMIT 1;
