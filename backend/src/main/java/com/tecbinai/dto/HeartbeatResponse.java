package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

/**
 * 心跳响应
 */
@Data
public class HeartbeatResponse {

    /**
     * 授权是否有效
     */
    private Boolean valid;

    /**
     * 剩余天数
     */
    private Integer daysRemaining;

    /**
     * 服务器时间（毫秒）
     */
    private Long serverTime;

    /**
     * 错误码（失败时）
     */
    private Integer errorCode;

    /**
     * 错误消息（失败时）
     */
    private String errorMessage;

    /**
     * RSA 签名（v1 私钥）
     * 签名内容格式: valid|daysRemaining|serverTime|tierLimit|revoked
     */
    private String signature;

    /**
     * RSA 签名（v2 私钥，密钥轮换期双签名）
     * v2 未配置时不返回此字段，老客户端忽略
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String signatureV2;

    /**
     * 服务端下发的 sessionSalt（Base64，心跳时刷新）
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String sessionSalt;

    /**
     * sessionSalt 过期时间（毫秒时间戳）
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long saltExpiresAt;

    /**
     * 服务端强制降级标志（纳入 RSA 签名，防剥离）
     * 空字符串/null 表示无限制，"basic" 表示强制降到基础版
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String tierLimit;

    /**
     * 授权码是否已被吊销（纳入 RSA 签名）
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean revoked;

    // ========== 静态工厂方法 ==========

    public static HeartbeatResponse success(int daysRemaining, long serverTime) {
        HeartbeatResponse response = new HeartbeatResponse();
        response.setValid(true);
        response.setDaysRemaining(daysRemaining);
        response.setServerTime(serverTime);
        return response;
    }

    public static HeartbeatResponse fail(int errorCode, String errorMessage, long serverTime) {
        HeartbeatResponse response = new HeartbeatResponse();
        response.setValid(false);
        response.setErrorCode(errorCode);
        response.setErrorMessage(errorMessage);
        response.setServerTime(serverTime);
        response.setDaysRemaining(0);
        return response;
    }

    /**
     * 生成签名内容（v2：包含 tierLimit 和 revoked）
     * 格式: valid|daysRemaining|serverTime|tierLimit|revoked
     */
    public String buildSignContent() {
        return String.format("%s|%d|%d|%s|%s",
            this.valid != null ? this.valid : false,
            this.daysRemaining != null ? this.daysRemaining : 0,
            this.serverTime != null ? this.serverTime : System.currentTimeMillis(),
            this.tierLimit != null ? this.tierLimit : "",
            this.revoked != null ? this.revoked : false
        );
    }
}
