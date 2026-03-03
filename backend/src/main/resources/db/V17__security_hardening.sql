-- ================================================
-- V17 迁移脚本：安全加固
-- 对应安全方案 v1.1：sessionSalt、设备信誉评分、增强限流
-- ================================================

-- 1. key_devices 表新增 session_salt 相关字段
ALTER TABLE key_devices
    ADD COLUMN session_salt VARCHAR(64) COMMENT '服务端下发的 sessionSalt（Base64，32字节随机数）' AFTER app_version,
    ADD COLUMN previous_salt VARCHAR(64) COMMENT '上一轮 sessionSalt（双 salt 防竞态）' AFTER session_salt,
    ADD COLUMN salt_expires_at BIGINT COMMENT 'sessionSalt 过期时间（毫秒时间戳）' AFTER previous_salt,
    ADD COLUMN previous_salt_expires_at BIGINT COMMENT '上一轮 salt 过期时间（毫秒时间戳）' AFTER salt_expires_at,
    ADD COLUMN device_reputation INT DEFAULT 100 COMMENT '设备信誉评分（0-100，初始100）' AFTER previous_salt_expires_at,
    ADD COLUMN sign_version INT DEFAULT 1 COMMENT '客户端当前使用的签名版本（1=旧版，2=v2 HMAC）' AFTER device_reputation;

-- 2. verification_keys 表新增吊销相关字段（补充已有 status='revoked' 的时间记录）
ALTER TABLE verification_keys
    ADD COLUMN revoked_at TIMESTAMP NULL COMMENT '吊销时间' AFTER revoke_reason;
