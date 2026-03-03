package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 客户端反馈上下文信息 DTO
 */
@Data
public class ClientFeedbackContext {
    
    /**
     * ClawdBot 版本号
     */
    @Size(max = 20, message = "版本号不能超过20字符")
    private String version;
    
    /**
     * 操作系统平台
     */
    @Size(max = 50, message = "平台信息不能超过50字符")
    private String platform;
    
    /**
     * 来源页面
     */
    @Size(max = 50, message = "页面标识不能超过50字符")
    private String page;
    
    /**
     * User Agent
     */
    @Size(max = 512, message = "User Agent 不能超过512字符")
    private String userAgent;
    
    /**
     * 客户端时间戳 (ISO 8601 格式)
     */
    @Size(max = 30, message = "时间戳格式不正确")
    private String timestamp;
}
