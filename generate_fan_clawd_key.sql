-- 生成真实的clawd激活码 - 粉丝热心赠送
-- 执行此SQL后会生成一个真实可用的激活码

-- 插入激活码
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
    NULL,
    CONCAT('clawd-', UNIX_TIMESTAMP(), '-fan'),
    '粉丝热心赠送',
    'active',
    NULL,
    NULL,
    0,
    9999,
    1,
    'basic',
    NULL,
    NOW()
);

-- 查询刚生成的激活码并显示详细信息
SELECT
    '==================== 激活码生成成功 ====================' AS '';

SELECT
    id AS 'ID',
    key_value AS '激活码',
    purchase_order_id AS '备注',
    status AS '状态',
    CASE
        WHEN expires_at IS NULL THEN '未激活（首次使用时自动设置）'
        ELSE CONCAT(expires_at, ' (', DATEDIFF(expires_at, NOW()), '天后过期)')
    END AS '过期时间',
    device_limit AS '设备限制',
    tier AS '等级',
    CASE
        WHEN key_value LIKE 'clawd-%' THEN '365天（1年）'
        WHEN key_value LIKE 'test-%' THEN '7天'
        ELSE '未知'
    END AS '有效期',
    created_at AS '创建时间'
FROM verification_keys
WHERE key_value LIKE 'clawd-%fan'
ORDER BY created_at DESC
LIMIT 1;

SELECT
    '========================================================' AS '';
SELECT
    '✓ 激活码已生成，状态：有效' AS '结果';
SELECT
    '✓ 备注：粉丝热心赠送' AS '';
SELECT
    '✓ 有效期：365天（从首次激活开始计算）' AS '';
SELECT
    '✓ 设备限制：1台（单设备模式）' AS '';
SELECT
    '✓ 功能：basic_chat, basic_skills, history_7days' AS '';
SELECT
    '========================================================' AS '';
