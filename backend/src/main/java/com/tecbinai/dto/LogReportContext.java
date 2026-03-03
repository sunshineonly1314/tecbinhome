package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class LogReportContext {

    @NotBlank(message = "版本号不能为空")
    @Size(max = 20, message = "版本号不能超过20字符")
    private String version;

    @Size(max = 50, message = "平台信息不能超过50字符")
    private String platform;

    @Size(max = 128, message = "主机名不能超过128字符")
    private String hostname;

    private Long uptime;

    @NotBlank(message = "时间戳不能为空")
    private String timestamp;
}
