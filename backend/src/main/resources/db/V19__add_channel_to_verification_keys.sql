-- 授权码增加渠道字段
ALTER TABLE verification_keys ADD COLUMN channel VARCHAR(50) DEFAULT NULL COMMENT '销售/分发渠道';
CREATE INDEX idx_vk_channel ON verification_keys (channel);
