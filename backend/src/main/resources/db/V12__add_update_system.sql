-- 热更新版本管理系统

-- 版本发布表
CREATE TABLE IF NOT EXISTS update_releases (
    id INT AUTO_INCREMENT PRIMARY KEY,
    version VARCHAR(32) NOT NULL UNIQUE COMMENT '版本号，如 1.2.3',
    channel ENUM('stable','beta') NOT NULL DEFAULT 'stable' COMMENT '更新通道',
    build_time DATETIME NOT NULL COMMENT '构建时间',
    git_commit VARCHAR(40) COMMENT 'Git SHA',
    release_notes_zh TEXT COMMENT '中文更新日志',
    release_notes_en TEXT COMMENT '英文更新日志',
    checksums_url VARCHAR(512) COMMENT 'checksums.json URL',
    manifest_url VARCHAR(512) COMMENT 'manifest.json URL',
    installer_win_url VARCHAR(512) NULL COMMENT 'Windows 安装器 URL',
    installer_mac_arm_url VARCHAR(512) NULL COMMENT 'macOS ARM64 DMG URL',
    installer_mac_x64_url VARCHAR(512) NULL COMMENT 'macOS x64 DMG URL',
    min_version VARCHAR(32) NULL COMMENT '低于此版本强制更新',
    is_mandatory BOOLEAN NOT NULL DEFAULT false COMMENT '是否强制更新',
    rollout_percentage INT NOT NULL DEFAULT 100 COMMENT '灰度比例 0-100',
    status ENUM('draft','active','suspended') NOT NULL DEFAULT 'active' COMMENT '版本状态',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_channel_status (channel, status),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='热更新版本发布表';

-- 增量包表
CREATE TABLE IF NOT EXISTS update_deltas (
    id INT AUTO_INCREMENT PRIMARY KEY,
    release_id INT NOT NULL COMMENT '关联版本 ID',
    from_version VARCHAR(32) NOT NULL COMMENT '源版本号',
    url VARCHAR(512) NOT NULL COMMENT 'delta 包 OSS URL',
    size BIGINT NOT NULL COMMENT 'delta 包字节数',
    sha256 VARCHAR(64) NOT NULL COMMENT 'delta 包 SHA256',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_release_from (release_id, from_version),
    CONSTRAINT fk_delta_release FOREIGN KEY (release_id) REFERENCES update_releases(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='热更新增量包表';

-- 更新上报表
CREATE TABLE IF NOT EXISTS update_reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    license_key_hash VARCHAR(64) NOT NULL COMMENT 'SHA256(key) 脱敏',
    device_id VARCHAR(128) NOT NULL COMMENT '设备 ID',
    from_version VARCHAR(32) NOT NULL COMMENT '更新前版本',
    to_version VARCHAR(32) NOT NULL COMMENT '更新后版本',
    status ENUM('ok','error','broken','redirect_to_installer') NOT NULL COMMENT '更新结果',
    mode ENUM('delta','installer') NOT NULL COMMENT '更新模式',
    duration_ms INT DEFAULT 0 COMMENT '耗时毫秒',
    downloaded_bytes BIGINT DEFAULT 0 COMMENT '下载字节数',
    files_changed INT DEFAULT 0 COMMENT '变更文件数',
    error_message TEXT NULL COMMENT '失败时的错误信息',
    platform VARCHAR(16) NOT NULL COMMENT '平台: win32/darwin',
    arch VARCHAR(16) NOT NULL COMMENT '架构: x64/arm64',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_to_version_status (to_version, status),
    INDEX idx_created_at (created_at),
    INDEX idx_device_id (device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='热更新结果上报表';
