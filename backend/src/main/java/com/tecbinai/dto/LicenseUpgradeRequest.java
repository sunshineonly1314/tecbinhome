package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 激活码升级请求（升级码 / 扩展包激活）
 */
@Data
public class LicenseUpgradeRequest {

    /**
     * 当前主激活码
     */
    @NotBlank(message = "currentKey不能为空")
    private String currentKey;

    /**
     * 升级码 / 扩展包码
     */
    @NotBlank(message = "upgradeKey不能为空")
    private String upgradeKey;

    /**
     * 设备ID
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;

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
     * HMAC-SHA256(currentKey|deviceId|timestamp|nonce, secretKey)
     */
    private String sign;

    /**
     * 客户端版本号
     */
    private String appVersion;
}
