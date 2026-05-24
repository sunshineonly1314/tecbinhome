package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * License 验证响应
 * 包含授权信息、通知列表、续费提醒、强制更新等
 */
@Data
public class LicenseVerifyResponse {
    
    /**
     * 授权是否有效
     */
    private Boolean valid;
    
    /**
     * 业务错误码（失败时）
     * 1001=授权码不存在, 1002=已过期, 1003=已撤销, 1004=设备超限, 
     * 1005=已被他人使用, 1006=签名无效, 1007=时间戳过期
     */
    private Integer errorCode;
    
    /**
     * 错误消息
     */
    private String errorMessage;
    
    /**
     * 授权信息（始终返回，失败时为 null）
     */
    private LicenseInfo license;
    
    /**
     * 设备信息
     */
    private DeviceInfo device;
    
    /**
     * 通知列表
     */
    private List<NotificationItem> notifications;
    
    /**
     * 续费提醒
     */
    private RenewalReminder renewalReminder;
    
    /**
     * 强制更新信息
     */
    private ForceUpdate forceUpdate;
    
    /**
     * 下次检查间隔（小时）
     */
    private Integer nextCheckAfterHours;
    
    /**
     * 服务器时间（用于客户端校对）
     */
    private Long serverTime;
    
    /**
     * RSA 签名（v1 私钥）
     * 签名内容格式: valid|tier|expiresAt|serverTime
     */
    private String signature;

    /**
     * RSA 签名（v2 私钥，密钥轮换期双签名）
     * 签名内容与 signature 相同，仅密钥不同
     * v2 未配置时不返回此字段，老客户端忽略
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String signatureV2;

    /**
     * 服务端下发的 sessionSalt（Base64，32字节随机数）
     * 客户端用于派生 v2 HMAC 签名密钥，旧版客户端忽略此字段
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String sessionSalt;

    /**
     * sessionSalt 过期时间（毫秒时间戳，24小时后过期）
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long saltExpiresAt;
    
    // ========== 业务错误码常量 ==========
    
    public static final int ERROR_KEY_NOT_FOUND = 1001;
    public static final int ERROR_KEY_EXPIRED = 1002;
    public static final int ERROR_KEY_REVOKED = 1003;
    public static final int ERROR_DEVICE_LIMIT = 1004;
    public static final int ERROR_KEY_BINDBY_OTHER = 1005;
    public static final int ERROR_INVALID_SIGN = 1006;
    public static final int ERROR_TIMESTAMP_EXPIRED = 1007;
    public static final int ERROR_KEY_EXHAUSTED = 1008;
    public static final int ERROR_UNBIND_COOLDOWN = 1009;  // 解绑冷却中
    public static final int ERROR_DEVICE_SWITCH_REQUIRED = 1010;  // 需要确认设备切换
    public static final int ERROR_DEVICE_SWITCH_COOLDOWN = 1011;  // 设备切换冷却中
    public static final int ERROR_TRIAL_USED = 1012;  // 设备已使用过免费试用
    
    // ========== 内部类 ==========
    
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class LicenseInfo {
        /** 服务端生成的激活码（仅 trial 试用时返回，客户端保存用于后续 heartbeat） */
        private String key;
        private String tier;           // 产品等级: basic/test/trial
        private String tierName;       // 等级名称: 基础版
        private LocalDateTime expiresAt;
        private Integer daysRemaining;
        private String keyType;        // key类型标识
        private List<String> features; // 功能列表
        
        /**
         * 技术支持群二维码（所有已激活用户返回）
         */
        private SupportQrcode supportQrcode;
        
        /**
         * 购买链接（仅 keyType=test/trial 时返回）
         */
        private String purchaseUrl;

        /**
         * 已激活扩展包列表（新版客户端 >=1.7.0 使用，老客户端忽略）
         * 始终返回数组（空数组 [] 或有内容）
         */
        private List<AddonInfo> addons;

        /**
         * 可升级信息（当前版本可升级时返回，无可升级则 null）
         */
        private UpgradeAvailableInfo upgradeAvailable;
    }
    
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class SupportQrcode {
        /**
         * 完整 data URL，格式 data:image/png;base64,{内容}
         */
        private String base64;
        
        /**
         * 群名称，前端直接展示
         */
        private String groupName;
    }
    
    @Data
    public static class DeviceInfo {
        private String deviceId;       // 当前设备ID
        private Integer deviceLimit;   // 最大设备数
        private Integer boundDevices;  // 已绑定设备数
        private Boolean isCurrentBound;// 当前设备是否已绑定
        
        // 设备切换相关（errorCode=1010时使用）
        private String existingDeviceId;    // 已绑定设备ID
        private String existingDeviceName;  // 已绑定设备名称
        private String existingOsInfo;      // 已绑定设备系统信息
        
        // 设备切换冷却相关（errorCode=1011时使用）
        private Integer cooldownRemainingHours;  // 冷却剩余小时数
        private String cooldownEndsAt;           // 冷却结束时间
    }
    
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class NotificationItem {
        private Long id;
        private String type;           // new_feature/renewal/upgrade/announcement/force_update
        private String title;
        private String content;
        private String displayStyle;   // dialog/banner/toast
        private Integer priority;
        private ActionInfo action;
        private Boolean showOnce;
        private LocalDateTime validUntil; // 通知有效期
    }
    
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ActionInfo {
        private String text;           // 按钮文字
        private String url;            // 按钮链接
        private String type;           // url/in_app/close
    }
    
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RenewalReminder {
        private Boolean show;          // 是否需要展示续费提醒
        private String urgency;        // info/warning/critical
        private String title;
        private String message;
        private String renewUrl;       // 续费链接
        private Integer daysRemaining;
    }
    
    @Data
    public static class ForceUpdate {
        private Boolean required;      // 是否需要强制更新
        private String minVersion;     // 最低版本要求
        private String latestVersion;  // 最新版本
        private String downloadUrl;    // 下载地址
        private String updateMessage;  // 更新说明
        private Boolean blocking;      // 是否阻止继续使用
    }
    
    /**
     * 已激活扩展包信息
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class AddonInfo {
        private String type;             // 扩展包类型: skills_premium/skills_s1/skills_s2
        private String name;             // 扩展包名称
        private LocalDateTime expiresAt; // 独立过期时间
        private List<String> features;   // 扩展包功能列表
    }

    /**
     * 可升级信息（basic → pro）
     */
    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class UpgradeAvailableInfo {
        private String targetTier;       // 目标版本: pro
        private String targetTierName;   // 目标版本名称: 高级版
        private Integer upgradePrice;    // 升级价格（元）
        private String description;      // 升级描述
    }

    // ========== 签名相关方法 ==========
    
    /**
     * 生成签名内容字符串
     * 格式: valid|tier|expiresAt|serverTime
     * 
     * 示例（成功）: true|basic|2026-12-31T23:59:59Z|1706947200000
     * 示例（失败）: false|||1706947200000
     */
    public String buildSignContent() {
        String tier = "";
        String expiresAt = "";
        
        if (Boolean.TRUE.equals(this.valid) && this.license != null) {
            tier = this.license.getTier() != null ? this.license.getTier() : "";
            if (this.license.getExpiresAt() != null) {
                // 转换为 ISO8601 UTC 格式
                expiresAt = this.license.getExpiresAt()
                    .atZone(java.time.ZoneOffset.UTC)
                    .format(java.time.format.DateTimeFormatter.ISO_INSTANT);
            }
        }
        
        return String.format("%s|%s|%s|%d",
            this.valid != null ? this.valid : false,
            tier,
            expiresAt,
            this.serverTime != null ? this.serverTime : System.currentTimeMillis()
        );
    }
    
    // ========== 静态工厂方法 ==========
    
    public static LicenseVerifyResponse invalid(int errorCode, String message) {
        LicenseVerifyResponse response = new LicenseVerifyResponse();
        response.setValid(false);
        response.setErrorCode(errorCode);
        response.setErrorMessage(message);
        response.setLicense(null);  // 显式设为 null，保持结构一致
        response.setServerTime(System.currentTimeMillis());
        return response;
    }
    
    public static LicenseVerifyResponse valid() {
        LicenseVerifyResponse response = new LicenseVerifyResponse();
        response.setValid(true);
        response.setNextCheckAfterHours(24);
        response.setServerTime(System.currentTimeMillis());
        return response;
    }
}
