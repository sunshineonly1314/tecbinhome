package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 设备列表请求（POST + 签名验证）
 */
@Data
public class DeviceListRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "key不能为空")
    private String key;
    
    /**
     * 当前设备ID
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;
    
    /**
     * 请求时间戳（毫秒）
     */
    @NotNull(message = "timestamp不能为空")
    private Long timestamp;
    
    /**
     * 随机数（防重放）
     */
    @NotBlank(message = "nonce不能为空")
    private String nonce;
    
    /**
     * 请求签名
     */
    @NotBlank(message = "sign不能为空")
    private String sign;
}
