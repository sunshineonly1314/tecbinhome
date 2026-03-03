package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 热更新结果上报实体
 */
@Data
@TableName("update_reports")
public class UpdateReport {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String licenseKeyHash;

    private String deviceId;

    private String fromVersion;

    private String toVersion;

    private String status;

    private String mode;

    private Integer durationMs;

    private Long downloadedBytes;

    private Integer filesChanged;

    private String errorMessage;

    private String platform;

    private String arch;

    private LocalDateTime createdAt;
}
