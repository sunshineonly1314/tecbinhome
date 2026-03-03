-- V4: 为 verification_keys 表添加使用次数字段
-- 每个秘钥最多只能使用 2 次

ALTER TABLE verification_keys 
ADD COLUMN use_count INT DEFAULT 0 COMMENT '已使用次数',
ADD COLUMN max_use_count INT DEFAULT 2 COMMENT '最大使用次数';

-- 更新已存在的记录
UPDATE verification_keys SET use_count = 0, max_use_count = 2 WHERE use_count IS NULL;
