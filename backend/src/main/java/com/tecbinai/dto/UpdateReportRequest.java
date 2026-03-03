package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 更新结果上报请求
 * POST /api/v1/update/report
 */
@Data
public class UpdateReportRequest {

    @NotBlank(message = "key不能为空")
    private String key;

    @NotBlank(message = "deviceId不能为空")
    private String deviceId;

    @NotBlank(message = "fromVersion不能为空")
    private String fromVersion;

    @NotBlank(message = "toVersion不能为空")
    private String toVersion;

    /** ok / error / broken / redirect_to_installer */
    @NotBlank(message = "status不能为空")
    private String status;

    /** delta / installer */
    @NotBlank(message = "mode不能为空")
    private String mode;

    private Integer durationMs;

    private Long downloadedBytes;

    private Integer filesChanged;

    private String error;

    @NotBlank(message = "platform不能为空")
    private String platform;

    @NotBlank(message = "arch不能为空")
    private String arch;
}
