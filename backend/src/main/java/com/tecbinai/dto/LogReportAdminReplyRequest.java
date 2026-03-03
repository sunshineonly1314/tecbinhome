package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class LogReportAdminReplyRequest {

    @NotBlank(message = "工单号无效")
    @Size(max = 6, message = "工单号无效")
    private String ticketCode;

    @NotBlank(message = "回复内容不能为空")
    @Size(max = 5000, message = "回复内容不能超过5000字符")
    private String content;

    /**
     * 可选状态：replied（默认） 或 closed
     */
    private String status;
}
