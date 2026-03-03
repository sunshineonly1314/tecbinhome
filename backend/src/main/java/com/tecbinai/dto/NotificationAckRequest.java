package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 通知确认请求
 * 客户端上报用户对通知的操作
 */
@Data
public class NotificationAckRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "key不能为空")
    private String key;
    
    /**
     * 设备ID
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;
    
    /**
     * 通知ID
     */
    @NotNull(message = "notificationId不能为空")
    private Long notificationId;
    
    /**
     * 用户行为: clicked/dismissed/closed
     */
    private String action;
}
