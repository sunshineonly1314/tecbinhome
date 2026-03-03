package com.tecbinai.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class LogReportRequest {

    @NotBlank(message = "报告ID无效")
    @Size(max = 64, message = "报告ID无效")
    private String id;

    @NotBlank(message = "设备ID无效")
    @Size(max = 128, message = "设备ID无效")
    private String deviceId;

    @NotBlank(message = "问题描述不能为空")
    @Size(min = 5, max = 2000, message = "问题描述需要5-2000个字符")
    private String description;

    @Size(max = 3, message = "最多只能上传3张图片")
    private List<String> attachments;

    @NotEmpty(message = "日志条目不能为空")
    @Size(max = 500, message = "日志条目最多500条")
    private List<String> logEntries;

    @NotNull(message = "上下文信息不能为空")
    @Valid
    private LogReportContext context;

    @NotBlank(message = "创建时间格式无效")
    private String createdAt;
}
