package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.util.List;

/**
 * License 验证请求
 * 客户端启动时调用
 */
@Data
public class LicenseVerifyRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "key不能为空")
    private String key;
    
    /**
     * 设备唯一标识（建议使用硬件指纹）
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;
    
    /**
     * 设备名称（可选）
     */
    private String deviceName;
    
    /**
     * 客户端版本号
     */
    private String appVersion;
    
    /**
     * 操作系统信息（可选）
     */
    private String osInfo;
    
    /**
     * 设备指纹（用于设备一致性验证）
     * 建议包含：CPU ID、磁盘序列号、MAC地址等硬件信息的哈希值
     */
    private String deviceFingerprint;
    
    /**
     * 已展示过的通知ID列表（用于过滤）
     */
    private List<Long> shownNotificationIds;
    
    // ========== 请求签名相关（防篡改/防重放）==========
    
    /**
     * 请求时间戳（毫秒）
     */
    private Long timestamp;
    
    /**
     * 随机数（防重放）
     */
    private String nonce;
    
    /**
     * 请求签名
     * 签名算法: HMAC-SHA256(key + deviceId + timestamp + nonce, secretKey)
     */
    private String sign;
}
