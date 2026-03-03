package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

/**
 * 独立二维码接口响应
 * POST /api/v1/support/qrcode
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SupportQrcodeApiResponse {

    private Boolean success;

    /**
     * 二维码数据（notModified=true 时不返回）
     */
    private QrcodeData data;

    /**
     * currentVersion 匹配时返回 true，客户端使用本地缓存
     */
    private Boolean notModified;

    /**
     * 错误信息
     */
    private String error;

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class QrcodeData {
        /**
         * 二维码图片 base64 data URL
         */
        private String base64;

        /**
         * 群名称
         */
        private String groupName;

        /**
         * 版本号，如 "v2026020801"
         */
        private String version;

        /**
         * 二维码过期时间戳 (Unix ms)
         */
        private Long expiresAt;

        /**
         * 剩余有效秒数
         */
        private Long ttlSeconds;
    }

    // ========== 静态工厂 ==========

    public static SupportQrcodeApiResponse success(QrcodeData data) {
        SupportQrcodeApiResponse resp = new SupportQrcodeApiResponse();
        resp.setSuccess(true);
        resp.setData(data);
        return resp;
    }

    public static SupportQrcodeApiResponse notModified() {
        SupportQrcodeApiResponse resp = new SupportQrcodeApiResponse();
        resp.setSuccess(true);
        resp.setNotModified(true);
        return resp;
    }

    public static SupportQrcodeApiResponse fail(String error) {
        SupportQrcodeApiResponse resp = new SupportQrcodeApiResponse();
        resp.setSuccess(false);
        resp.setError(error);
        return resp;
    }

    public static SupportQrcodeApiResponse empty() {
        SupportQrcodeApiResponse resp = new SupportQrcodeApiResponse();
        resp.setSuccess(true);
        resp.setData(null);
        return resp;
    }
}
