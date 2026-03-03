package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 授权码设备绑定实体
 * 记录一个授权码绑定的所有设备
 */
@Data
@TableName("key_devices")
public class KeyDevice {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 关联的 verification_keys.id
     */
    private Long keyId;
    
    /**
     * 授权码（冗余便于查询）
     */
    private String keyValue;
    
    /**
     * 设备唯一标识
     */
    private String deviceId;
    
    /**
     * 设备名称
     */
    private String deviceName;
    
    /**
     * 设备指纹详情
     */
    private String deviceFingerprint;
    
    /**
     * 操作系统信息
     */
    private String osInfo;
    
    /**
     * 客户端版本
     */
    private String appVersion;
    
    /**
     * 首次绑定时间
     */
    private LocalDateTime firstBindAt;
    
    /**
     * 最后活跃时间
     */
    private LocalDateTime lastActiveAt;
    
    /**
     * 是否有效（解绑后置为 false）
     */
    private Boolean isActive;
    
    /**
     * 解绑时间（用于计算冷却期）
     */
    private LocalDateTime unbindAt;

    /**
     * 服务端下发的 sessionSalt（Base64，32字节随机数）
     */
    private String sessionSalt;

    /**
     * 上一轮 sessionSalt（双 salt 防竞态）
     */
    private String previousSalt;

    /**
     * sessionSalt 过期时间（毫秒时间戳）
     */
    private Long saltExpiresAt;

    /**
     * 上一轮 salt 过期时间（毫秒时间戳）
     */
    private Long previousSaltExpiresAt;

    /**
     * 设备信誉评分（0-100，初始100）
     */
    private Integer deviceReputation;

    /**
     * 客户端当前使用的签名版本（1=旧版，2=v2 HMAC）
     */
    private Integer signVersion;
}
