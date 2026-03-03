package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * 心跳请求（带签名验证）
 * 客户端每24小时调用一次
 */
@Data
public class HeartbeatRequest {
    
    /**
     * 授权码
     */
    @NotBlank(message = "key不能为空")
    private String key;
    
    /**
     * 设备唯一标识
     */
    @NotBlank(message = "deviceId不能为空")
    private String deviceId;
    
    /**
     * 请求时间戳（毫秒）
     */
    @NotNull(message = "timestamp不能为空")
    private Long timestamp;
    
    /**
     * 随机数（防重放）
     */
    @NotBlank(message = "nonce不能为空")
    private String nonce;
    
    /**
     * 请求签名
     * 签名算法: HMAC-SHA256(key|deviceId|timestamp|nonce, secretKey)
     */
    @NotBlank(message = "sign不能为空")
    private String sign;

    /**
     * 签名版本（1=v1旧版 HMAC，2=v2 HKDF+sessionSalt）
     * 不传或传1时按 v1 处理，兼容旧客户端
     */
    private Integer signVersion;

    /**
     * 客户端运行时健康信号（可选，辅助信号）
     */
    private ClientHealth clientHealth;

    @Data
    public static class ClientHealth {
        /**
         * 是否有调试端口
         */
        private Boolean hasDebugger;

        /**
         * execArgv 是否包含可疑参数
         */
        private Boolean suspiciousArgs;

        /**
         * 离线缓存完整性状态: ok / hmac_fail / rsa_fail / missing
         */
        private String cacheStatus;

        /**
         * 客户端版本
         */
        private String appVersion;
    }
}
