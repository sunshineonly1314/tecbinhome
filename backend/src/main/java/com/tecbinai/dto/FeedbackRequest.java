package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * 反馈请求 DTO
 */
@Data
public class FeedbackRequest {
    
    @NotBlank(message = "反馈内容不能为空")
    @Size(max = 2000, message = "反馈内容不能超过2000字")
    private String content;
    
    @Size(max = 200, message = "联系方式不能超过200字")
    private String contact;
    
    @Size(max = 50, message = "页面标识不能超过50字")
    private String page;
}
