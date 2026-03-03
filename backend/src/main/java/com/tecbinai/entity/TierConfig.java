package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 版本功能配置
 */
@Data
@TableName("tier_config")
public class TierConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 版本: basic/pro/test/trial
     */
    private String tier;

    /**
     * 功能代码
     */
    private String featureCode;

    /**
     * 功能名称（展示用）
     */
    private String featureName;

    /**
     * 功能描述
     */
    private String description;

    /**
     * 是否启用
     */
    private Boolean isActive;

    private LocalDateTime createdAt;
}
