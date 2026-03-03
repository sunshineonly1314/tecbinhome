package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 设备解绑请求
 */
@Data
public class DeviceUnbindRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "key不能为空")
    private String key;
    
    /**
     * 要解绑的设备ID
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;
    
    /**
     * 请求时间戳（用于签名验证）
     */
    private Long timestamp;
    
    /**
     * 随机数（防重放）
     */
    private String nonce;
    
    /**
     * 请求签名
     */
    private String sign;
}
