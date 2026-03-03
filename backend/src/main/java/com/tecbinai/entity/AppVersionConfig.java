package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 应用版本配置实体
 * 用于强制更新检查
 */
@Data
@TableName("app_version_config")
public class AppVersionConfig {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 平台: windows/mac/linux
     */
    private String platform;
    
    /**
     * 最低支持版本
     */
    private String minVersion;
    
    /**
     * 最新版本
     */
    private String latestVersion;
    
    /**
     * 下载地址
     */
    private String downloadUrl;
    
    /**
     * 更新说明
     */
    private String updateMessage;
    
    /**
     * 是否强制更新
     */
    private Boolean forceUpdate;
    
    /**
     * 是否启用
     */
    private Boolean isActive;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
