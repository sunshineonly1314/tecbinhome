package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 独立二维码接口请求
 * POST /api/v1/support/qrcode
 */
@Data
public class SupportQrcodeRequest {

    @NotBlank(message = "授权码不能为空")
    private String key;

    @NotBlank(message = "设备ID不能为空")
    private String deviceId;

    @NotBlank(message = "用户类型不能为空")
    private String keyType;

    /**
     * 当前缓存的版本号，支持 304 机制
     */
    private String currentVersion;
}
