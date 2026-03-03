package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 激活码功能权限（扩展包用）
 */
@Data
@TableName("key_features")
public class KeyFeature {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 主激活码ID (verification_keys.id)
     */
    private Long keyId;

    /**
     * 功能代码
     */
    private String featureCode;

    /**
     * 授予时间
     */
    private LocalDateTime grantedAt;

    /**
     * 独立过期时间（扩展包用）
     */
    private LocalDateTime expiresAt;

    /**
     * 来源: tier/addon/upgrade
     */
    private String source;

    /**
     * 来源激活码ID
     */
    private Long sourceKeyId;
}
