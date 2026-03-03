package com.tecbinai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Gitee 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "gitee")
public class GiteeConfig {

    /**
     * Gitee API 基础地址
     */
    private String apiBase = "https://gitee.com/api/v5";

    /**
     * 仓库所有者
     */
    private String owner = "tecbinai";

    /**
     * 仓库名称
     */
    private String repo = "skills";

    /**
     * 分支名称
     */
    private String branch = "master";

    /**
     * 私有仓库访问令牌（可选，公开仓库无需配置）
     */
    private String accessToken;

    /**
     * 同步间隔（秒），默认 1 小时
     */
    private Integer syncInterval = 3600;

    /**
     * 获取仓库内容 API URL
     */
    public String getContentsUrl(String path) {
        String url = String.format("%s/repos/%s/%s/contents/%s?ref=%s",
                apiBase, owner, repo, path, branch);
        if (accessToken != null && !accessToken.isEmpty()) {
            url += "&access_token=" + accessToken;
        }
        return url;
    }

    /**
     * 获取原始文件内容 URL
     */
    public String getRawUrl(String path) {
        return String.format("https://gitee.com/%s/%s/raw/%s/%s",
                owner, repo, branch, path);
    }
}
