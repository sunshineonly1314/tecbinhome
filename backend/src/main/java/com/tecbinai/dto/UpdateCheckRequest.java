package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 更新检查请求
 * POST /api/v1/update/check
 */
@Data
public class UpdateCheckRequest {

    @NotBlank(message = "key不能为空")
    private String key;

    @NotBlank(message = "deviceId不能为空")
    private String deviceId;

    @NotBlank(message = "appVersion不能为空")
    private String appVersion;

    @NotBlank(message = "platform不能为空")
    private String platform;

    @NotBlank(message = "arch不能为空")
    private String arch;

    /** 更新通道: stable(默认) / beta */
    private String channel;

    /** 设备指纹（32位hex） */
    private String deviceFingerprint;

    /** 毫秒时间戳（签名用） */
    private Long timestamp;

    /** 16位随机串（签名用） */
    private String nonce;

    /** HMAC-SHA256 签名 */
    private String sign;
}
