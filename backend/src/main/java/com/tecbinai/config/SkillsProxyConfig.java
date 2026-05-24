package com.tecbinai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * ClawdSkillsProxy API 配置
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "skills-proxy")
public class SkillsProxyConfig {

    /**
     * API 基础地址
     */
    private String baseUrl = "http://127.0.0.1:8080";

    /**
     * 鉴权 Token
     */
    private String token = "";

    /**
     * 同步间隔（秒），默认 1 小时
     */
    private Integer syncInterval = 3600;

    /**
     * 批量下载每批数量（最大500）
     */
    private Integer batchSize = 200;

    /**
     * 获取索引 URL
     */
    public String getIndexUrl() {
        return baseUrl + "/api/skills/index";
    }

    /**
     * 获取批量下载 URL
     */
    public String getDownloadUrl() {
        return baseUrl + "/api/skills/download";
    }

    /**
     * 获取单个文件下载 URL
     */
    public String getSingleFileUrl(String skillId) {
        return baseUrl + "/api/skills/file/" + skillId;
    }

    /**
     * 获取鉴权 Header 值
     */
    public String getAuthHeader() {
        return "Bearer " + token;
    }
}
