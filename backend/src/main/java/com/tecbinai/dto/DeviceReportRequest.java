package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 设备上报请求（免费试用版）
 * 客户端启动时和每4小时定期上报
 */
@Data
public class DeviceReportRequest {

    /**
     * 设备唯一标识（32位hex，BIOS UUID + MAC 哈希）
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;

    /**
     * 主机名
     */
    private String deviceName;

    /**
     * 操作系统信息
     */
    private String osInfo;

    /**
     * 客户端版本
     */
    private String appVersion;

    /**
     * 模式：trial=免费试用
     */
    private String mode;

    /**
     * 上报时间戳（毫秒）
     */
    @NotNull(message = "timestamp不能为空")
    private Long timestamp;
}
