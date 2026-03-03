package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 热更新版本发布实体
 */
@Data
@TableName("update_releases")
public class UpdateRelease {

    @TableId(type = IdType.AUTO)
    private Integer id;

    private String version;

    private String channel;

    private LocalDateTime buildTime;

    private String gitCommit;

    private String releaseNotesZh;

    private String releaseNotesEn;

    private String checksumsUrl;

    private String manifestUrl;

    private String installerWinUrl;

    private String installerMacArmUrl;

    private String installerMacX64Url;

    private String minVersion;

    private Boolean isMandatory;

    private Integer rolloutPercentage;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
