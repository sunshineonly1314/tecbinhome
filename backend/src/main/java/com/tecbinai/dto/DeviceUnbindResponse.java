package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备解绑响应
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DeviceUnbindResponse {
    
    /**
     * 是否成功
     */
    private Boolean success;
    
    /**
     * 错误码
     */
    private Integer errorCode;
    
    /**
     * 错误消息
     */
    private String errorMessage;
    
    /**
     * 冷却剩余小时数（解绑冷却中时返回）
     */
    private Integer cooldownRemainingHours;
    
    /**
     * 冷却结束时间（解绑冷却中时返回）
     */
    private LocalDateTime cooldownEndsAt;
    
    // ========== 静态工厂方法 ==========
    
    public static DeviceUnbindResponse success() {
        DeviceUnbindResponse response = new DeviceUnbindResponse();
        response.setSuccess(true);
        return response;
    }
    
    public static DeviceUnbindResponse fail(int errorCode, String errorMessage) {
        DeviceUnbindResponse response = new DeviceUnbindResponse();
        response.setSuccess(false);
        response.setErrorCode(errorCode);
        response.setErrorMessage(errorMessage);
        return response;
    }
    
    public static DeviceUnbindResponse cooldown(int remainingHours, LocalDateTime endsAt) {
        DeviceUnbindResponse response = new DeviceUnbindResponse();
        response.setSuccess(false);
        response.setErrorCode(1009);  // ERROR_UNBIND_COOLDOWN
        response.setErrorMessage(String.format("解绑冷却中，请 %d 小时后再试", remainingHours));
        response.setCooldownRemainingHours(remainingHours);
        response.setCooldownEndsAt(endsAt);
        return response;
    }
}
