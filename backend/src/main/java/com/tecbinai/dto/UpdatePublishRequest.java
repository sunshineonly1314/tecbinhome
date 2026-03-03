package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

/**
 * 版本发布注册请求（CI/CD 调用）
 * POST /admin/api/v1/update/publish
 */
@Data
public class UpdatePublishRequest {

    @NotBlank(message = "version不能为空")
    private String version;

    /** stable / beta */
    private String channel;

    @NotBlank(message = "buildTime不能为空")
    private String buildTime;

    private String gitCommit;

    @NotBlank(message = "checksumsUrl不能为空")
    private String checksumsUrl;

    @NotBlank(message = "manifestUrl不能为空")
    private String manifestUrl;

    /** { "zh-CN": "...", "en-US": "..." } */
    @NotNull(message = "releaseNotes不能为空")
    private Map<String, String> releaseNotes;

    /** [{ fromVersion, url, size, sha256 }] */
    private List<DeltaItem> deltas;

    private String installerWinUrl;

    private String installerMacArmUrl;

    private String installerMacX64Url;

    /** 灰度比例，默认 10 */
    private Integer rolloutPercentage;

    @Data
    public static class DeltaItem {
        @NotBlank
        private String fromVersion;
        @NotBlank
        private String url;
        @NotNull
        private Long size;
        @NotBlank
        private String sha256;
    }
}
