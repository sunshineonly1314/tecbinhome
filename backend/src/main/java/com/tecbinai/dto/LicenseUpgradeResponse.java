package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

/**
 * 激活码升级响应
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LicenseUpgradeResponse {

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 升级类型: tier_upgrade / addon
     */
    private String upgradeType;

    /**
     * 原版本
     */
    private String fromTier;

    /**
     * 新版本
     */
    private String toTier;

    /**
     * 提示消息
     */
    private String message;

    /**
     * 升级后的完整授权信息（成功时返回）
     */
    private LicenseVerifyResponse.LicenseInfo license;

    /**
     * RSA 签名 v1（格式与 verify 一致: true|{newTier}|{expiresAt}|{serverTime}）
     */
    private String signature;

    /**
     * RSA 签名 v2
     */
    private String signatureV2;

    /**
     * 服务器时间
     */
    private Long serverTime;

    // ========== 错误相关 ==========

    /**
     * 错误码 (2001-2005)
     */
    private Integer errorCode;

    /**
     * 错误消息
     */
    private String errorMessage;

    /**
     * 升级码/扩展码过期时间（仅 errorCode=2004 时返回）
     */
    private String expiredAt;

    // ========== 错误码常量 ==========

    public static final int ERROR_UPGRADE_KEY_INVALID = 2001;    // 升级码/扩展码不存在或已使用
    public static final int ERROR_TIER_MISMATCH = 2002;          // 当前版本不匹配
    public static final int ERROR_CURRENT_KEY_INVALID = 2003;    // 主激活码无效或已过期
    public static final int ERROR_UPGRADE_KEY_EXPIRED = 2004;    // 升级码/扩展码已过期
    public static final int ERROR_ADDON_DUPLICATE = 2005;        // 扩展包重复激活

    // ========== 静态工厂方法 ==========

    public static LicenseUpgradeResponse success(String upgradeType, String fromTier, String toTier, String message) {
        LicenseUpgradeResponse response = new LicenseUpgradeResponse();
        response.setSuccess(true);
        response.setUpgradeType(upgradeType);
        response.setFromTier(fromTier);
        response.setToTier(toTier);
        response.setMessage(message);
        response.setServerTime(System.currentTimeMillis());
        return response;
    }

    public static LicenseUpgradeResponse fail(int errorCode, String errorMessage) {
        LicenseUpgradeResponse response = new LicenseUpgradeResponse();
        response.setSuccess(false);
        response.setErrorCode(errorCode);
        response.setErrorMessage(errorMessage);
        response.setServerTime(System.currentTimeMillis());
        return response;
    }

    /**
     * 生成签名内容（与 verify 一致: valid|tier|expiresAt|serverTime）
     */
    public String buildSignContent() {
        String tier = "";
        String expiresAt = "";

        if (Boolean.TRUE.equals(this.success) && this.license != null) {
            tier = this.license.getTier() != null ? this.license.getTier() : "";
            if (this.license.getExpiresAt() != null) {
                expiresAt = this.license.getExpiresAt()
                    .atZone(java.time.ZoneOffset.UTC)
                    .format(java.time.format.DateTimeFormatter.ISO_INSTANT);
            }
        }

        return String.format("%s|%s|%s|%d",
            this.success != null ? this.success : false,
            tier,
            expiresAt,
            this.serverTime != null ? this.serverTime : System.currentTimeMillis()
        );
    }
}
