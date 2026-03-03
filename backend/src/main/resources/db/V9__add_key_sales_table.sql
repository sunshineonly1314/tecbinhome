-- 授权码销售记录表
-- 用于记录授权码的实际销售情况，包括价格、渠道、客户信息等
-- 与 verification_keys 表分离，便于财务核算和销售分析

CREATE TABLE IF NOT EXISTS key_sales (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    key_value VARCHAR(128) NOT NULL COMMENT '授权码',
    
    -- 销售信息
    sale_price DECIMAL(10,2) NOT NULL COMMENT '实际售价（元）',
    original_price DECIMAL(10,2) DEFAULT 88.00 COMMENT '原价（元）',
    discount_rate DECIMAL(3,2) DEFAULT 1.00 COMMENT '折扣率（0.5=半价）',
    
    -- 客户信息
    customer_name VARCHAR(64) COMMENT '客户昵称/备注',
    customer_contact VARCHAR(128) COMMENT '客户联系方式（微信/QQ/手机）',
    
    -- 渠道信息
    channel ENUM('xianyu', 'wechat', 'direct', 'other') DEFAULT 'direct' COMMENT '销售渠道：闲鱼/微信/直销/其他',
    order_id VARCHAR(128) COMMENT '外部订单号（闲鱼订单号等）',
    
    -- 备注
    remark TEXT COMMENT '备注说明',
    
    -- 时间
    sold_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '售出时间',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '记录创建时间',
    
    INDEX idx_key_value (key_value),
    INDEX idx_sold_at (sold_at),
    INDEX idx_channel (channel)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='授权码销售记录表';

-- 插入第一条销售记录
INSERT INTO key_sales (key_value, sale_price, original_price, discount_rate, customer_name, channel, remark, sold_at)
VALUES (
    'clawd-1770272798234-1gr85xei',
    44.00,      -- 半价 88/2
    88.00,      -- 原价
    0.50,       -- 半价
    '大哥',     -- 客户备注
    'direct',   -- 直销
    '首单半价优惠，直接联系成交',
    NOW()
);
