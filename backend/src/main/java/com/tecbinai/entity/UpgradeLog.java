package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激活码升级记录
 */
@Data
@TableName("upgrade_log")
public class UpgradeLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 被升级的主激活码ID
     */
    private Long targetKeyId;

    /**
     * 使用的升级码/扩展码ID
     */
    private Long upgradeKeyId;

    /**
     * 原版本
     */
    private String fromTier;

    /**
     * 目标版本
     */
    private String toTier;

    /**
     * 升级时间
     */
    private LocalDateTime upgradedAt;

    /**
     * user/admin
     */
    private String operatorType;

    /**
     * 备注
     */
    private String remark;
}
