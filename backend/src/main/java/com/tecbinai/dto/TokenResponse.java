package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

/**
 * 短期令牌响应
 * 
 * POST /api/v1/license/token
 */
@Data
public class TokenResponse {
    
    /**
     * 是否成功
     */
    private Boolean success;
    
    /**
     * 令牌信息（成功时返回）
     */
    private LicenseToken token;
    
    /**
     * 错误码（失败时返回）
     */
    private Integer errorCode;
    
    /**
     * 错误信息（失败时返回）
     */
    private String errorMessage;
    
    // ==================== 静态工厂方法 ====================
    
    /**
     * 成功响应
     */
    public static TokenResponse success(LicenseToken token) {
        TokenResponse response = new TokenResponse();
        response.setSuccess(true);
        response.setToken(token);
        return response;
    }
    
    /**
     * 失败响应
     */
    public static TokenResponse fail(int errorCode, String errorMessage) {
        TokenResponse response = new TokenResponse();
        response.setSuccess(false);
        response.setErrorCode(errorCode);
        response.setErrorMessage(errorMessage);
        return response;
    }
    
    // ==================== 令牌内部类 ====================
    
    /**
     * 令牌信息
     */
    @Data
    public static class LicenseToken {
        
        /**
         * 令牌唯一 ID
         */
        private String tokenId;
        
        /**
         * 授权码
         */
        private String licenseKey;
        
        /**
         * 设备 ID
         */
        private String deviceId;
        
        /**
         * 签发时间（毫秒时间戳）
         */
        private Long issuedAt;
        
        /**
         * 过期时间（毫秒时间戳，签发后 1 小时）
         */
        private Long expiresAt;
        
        /**
         * 允许的功能列表，"*" 表示全部
         */
        private List<String> allowedFeatures;
        
        /**
         * Skill 内容解密密钥（Base64，44字符）
         * 服务端用 HMAC-SHA256 对 deviceId 确定性派生，新客户端（v1.1.21+）专用
         * 老客户端忽略此字段
         */
        private String skillKey;

        /**
         * RSA 签名（v1 私钥）
         * 新格式（clientVersion >= 1.1.21）: tokenId|licenseKey|deviceId|issuedAt|expiresAt|features|skillKey
         * 旧格式（无 clientVersion）: tokenId|licenseKey|deviceId|issuedAt|expiresAt|features
         */
        private String signature;

        /**
         * RSA 签名（v2 私钥，密钥轮换期双签名）
         * v2 未配置时不返回此字段，老客户端忽略
         */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private String signatureV2;
    }
}
