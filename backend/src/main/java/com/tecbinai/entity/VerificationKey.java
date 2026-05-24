package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 验证秘钥实体
 */
@Data
@TableName("verification_keys")
public class VerificationKey {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 用户 ID
     */
    private Long userId;
    
    /**
     * 秘钥值
     */
    private String keyValue;
    
    /**
     * 闲鱼订单号
     */
    private String purchaseOrderId;
    
    /**
     * 状态: active, expired, revoked
     */
    private String status;
    
    /**
     * 过期时间
     */
    private LocalDateTime expiresAt;
    
    /**
     * 激活时间（绑定用户的时间）
     */
    private LocalDateTime activatedAt;
    
    /**
     * 已使用次数
     */
    private Integer useCount;
    
    /**
     * 最大使用次数（默认2次）
     */
    private Integer maxUseCount;
    
    /**
     * 最大绑定设备数（默认2台）
     */
    private Integer deviceLimit;
    
    /**
     * 最后验证时间
     */
    private LocalDateTime lastVerifyAt;
    
    /**
     * 产品等级: basic/pro/test/trial
     */
    private String tier;

    /**
     * 激活码类型: license(版本码)/upgrade(升级码)/addon(扩展包码)
     */
    private String keyType;

    /**
     * 升级码专用：源版本(如basic)
     */
    private String upgradeFromTier;

    /**
     * 升级码专用：目标版本(如pro)
     */
    private String upgradeToTier;

    /**
     * 升级码/扩展包激活后关联到的主激活码ID
     */
    private Long parentKeyId;

    /**
     * 扩展包类型: skills_premium/skills_s1/skills_s2
     */
    private String addonType;

    /**
     * 销售/分发渠道
     */
    private String channel;

    /**
     * 撤销原因/自定义消息
     */
    private String revokeReason;

    /**
     * 吊销时间
     */
    private LocalDateTime revokedAt;

    /**
     * 设备清理次数
     */
    private Integer deviceCleanCount;

    /**
     * 最后一次设备清理时间
     */
    private LocalDateTime lastDeviceCleanAt;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
