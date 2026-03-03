-- V10: 技术支持群二维码管理表
-- 将二维码从本地文件方案迁移到数据库统一管理

CREATE TABLE IF NOT EXISTS support_qrcode_groups (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  group_type    VARCHAR(20)  NOT NULL COMMENT 'official=正式用户群, test=试用群',
  group_name    VARCHAR(100) NOT NULL COMMENT '群显示名称，如"技术支持群 3"',
  qrcode_image  MEDIUMBLOB   NOT NULL COMMENT '二维码图片原始数据',
  image_mime    VARCHAR(20)  NOT NULL DEFAULT 'image/png' COMMENT 'MIME类型：image/png, image/jpeg, image/webp',
  is_enabled    TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否启用（0=停用，群满员时设为0）',
  sort_order    INT          NOT NULL DEFAULT 0 COMMENT '排序序号（用于稳定分配，不要随便改）',
  member_count  INT          DEFAULT 0 COMMENT '当前群人数（运维参考）',
  max_members   INT          DEFAULT 200 COMMENT '群人数上限',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  expired_at    DATETIME     NULL COMMENT '二维码过期时间（企微群码7天过期）',
  INDEX idx_group_type_enabled (group_type, is_enabled, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技术支持群二维码';
