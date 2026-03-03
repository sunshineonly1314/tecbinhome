package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.Map;

/**
 * 更新检查响应
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class UpdateCheckResponse {

    private Boolean hasUpdate;

    /** delta / installer */
    private String updateType;

    private Boolean mandatory;

    private String version;

    private String buildTime;

    private Map<String, String> releaseNotes;

    /** 增量包下载信息（updateType=delta 时） */
    private DeltaDownload download;

    /** 安装器下载链接（updateType=installer 时） */
    private InstallerInfo installer;

    /** 提示消息（无更新 / 版本过旧等） */
    private String message;

    /** 授权错误标记 */
    private Boolean error;

    /** 授权错误码 */
    private Integer errorCode;

    /** 授权错误消息 */
    private String errorMessage;

    /** 续费链接 */
    private String renewUrl;

    /** 下次检查间隔（秒） */
    private Integer nextCheckAfterSeconds;

    // ========== 内部类 ==========

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class DeltaDownload {
        private String url;
        private Long size;
        private String sha256;
        private String checksums;
        private String manifest;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class InstallerInfo {
        private String win64;
        private String macArm64;
        private String macX64;
    }

    // ========== 静态工厂方法 ==========

    public static UpdateCheckResponse noUpdate() {
        UpdateCheckResponse resp = new UpdateCheckResponse();
        resp.setHasUpdate(false);
        resp.setMessage("已是最新版本");
        resp.setNextCheckAfterSeconds(86400);
        return resp;
    }

    public static UpdateCheckResponse licenseError(int errorCode, String errorMessage) {
        UpdateCheckResponse resp = new UpdateCheckResponse();
        resp.setHasUpdate(false);
        resp.setError(true);
        resp.setErrorCode(errorCode);
        resp.setErrorMessage(errorMessage);
        resp.setRenewUrl("https://www.obplugins.cn/pricing");
        resp.setNextCheckAfterSeconds(3600);
        return resp;
    }
}
