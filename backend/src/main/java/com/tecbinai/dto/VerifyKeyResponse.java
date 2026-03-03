package com.tecbinai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 验证秘钥响应 DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VerifyKeyResponse {
    
    /**
     * 是否有效
     */
    private boolean valid;
    
    /**
     * 秘钥状态
     */
    private String status;
    
    /**
     * 过期时间
     */
    private LocalDateTime expiresAt;
    
    /**
     * 提示消息
     */
    private String message;
    
    public static VerifyKeyResponse valid(String status, LocalDateTime expiresAt) {
        return new VerifyKeyResponse(true, status, expiresAt, "秘钥有效");
    }
    
    public static VerifyKeyResponse validWithMessage(String status, LocalDateTime expiresAt, String message) {
        return new VerifyKeyResponse(true, status, expiresAt, message);
    }
    
    public static VerifyKeyResponse invalid(String message) {
        return new VerifyKeyResponse(false, null, null, message);
    }
}
