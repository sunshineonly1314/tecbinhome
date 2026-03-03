package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 短期令牌请求参数
 * 
 * POST /api/v1/license/token
 */
@Data
public class TokenRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "授权码不能为空")
    private String licenseKey;
    
    /**
     * 设备 ID
     */
    @NotBlank(message = "设备ID不能为空")
    private String deviceId;
    
    /**
     * 请求时间戳（毫秒）
     */
    @NotNull(message = "时间戳不能为空")
    private Long timestamp;
    
    /**
     * 随机数（防重放）
     */
    @NotBlank(message = "nonce不能为空")
    private String nonce;
    
    /**
     * 客户端版本号（v1.1.21+ 必须携带）
     * 用于服务端判断签名格式：>= 1.1.21 使用含 skillKey 的新签名格式
     */
    private String clientVersion;

    /**
     * 请求签名
     * 签名算法: HMAC-SHA256(licenseKey + deviceId + timestamp + nonce, licenseKey)
     */
    @NotBlank(message = "签名不能为空")
    private String sign;
}
