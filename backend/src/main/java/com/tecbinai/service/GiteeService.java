package com.tecbinai.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.tecbinai.config.GiteeConfig;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Gitee API 对接服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GiteeService {

    private final GiteeConfig giteeConfig;

    /**
     * 获取仓库目录内容
     *
     * @param path 目录路径，空字符串表示根目录
     * @return 文件/目录列表
     */
    public List<GiteeContent> getContents(String path) {
        String url = giteeConfig.getContentsUrl(path == null ? "" : path);
        log.info("Fetching Gitee contents: {}", url);

        try {
            HttpResponse response = HttpRequest.get(url)
                    .timeout(30000)
                    .execute();

            if (!response.isOk()) {
                log.error("Gitee API error: {} - {}", response.getStatus(), response.body());
                return new ArrayList<>();
            }

            String body = response.body();
            List<GiteeContent> contents = new ArrayList<>();

            // 判断返回的是数组还是单个对象
            if (body.trim().startsWith("[")) {
                JSONArray array = JSONUtil.parseArray(body);
                for (int i = 0; i < array.size(); i++) {
                    contents.add(parseContent(array.getJSONObject(i)));
                }
            } else {
                contents.add(parseContent(JSONUtil.parseObj(body)));
            }

            return contents;
        } catch (Exception e) {
            log.error("Failed to fetch Gitee contents: {}", e.getMessage(), e);
            return new ArrayList<>();
        }
    }

    /**
     * 获取文件原始内容
     *
     * @param path 文件路径
     * @return 文件内容
     */
    public String getFileContent(String path) {
        String url = giteeConfig.getRawUrl(path);
        log.info("Fetching Gitee raw file: {}", url);

        try {
            HttpResponse response = HttpRequest.get(url)
                    .timeout(30000)
                    .execute();

            if (!response.isOk()) {
                log.error("Gitee raw file error: {} - {}", response.getStatus(), response.body());
                return null;
            }

            return response.body();
        } catch (Exception e) {
            log.error("Failed to fetch Gitee file: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 获取文件内容（通过 API，包含 Base64 编码）
     *
     * @param path 文件路径
     * @return 文件内容
     */
    public String getFileContentViaApi(String path) {
        String url = giteeConfig.getContentsUrl(path);
        log.info("Fetching Gitee file via API: {}", url);

        try {
            HttpResponse response = HttpRequest.get(url)
                    .timeout(30000)
                    .execute();

            if (!response.isOk()) {
                log.error("Gitee API error: {} - {}", response.getStatus(), response.body());
                return null;
            }

            JSONObject obj = JSONUtil.parseObj(response.body());
            String content = obj.getStr("content");
            String encoding = obj.getStr("encoding");

            if ("base64".equals(encoding) && StrUtil.isNotBlank(content)) {
                // 移除换行符后解码
                content = content.replaceAll("\\s", "");
                return new String(Base64.getDecoder().decode(content), StandardCharsets.UTF_8);
            }

            return content;
        } catch (Exception e) {
            log.error("Failed to fetch Gitee file via API: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 获取所有技能目录
     * 假设每个技能是根目录下的一个子目录
     *
     * @return 技能目录列表
     */
    public List<GiteeContent> getSkillDirectories() {
        List<GiteeContent> contents = getContents("");
        List<GiteeContent> directories = new ArrayList<>();

        for (GiteeContent content : contents) {
            // 只获取目录，排除隐藏目录和特殊文件
            if ("dir".equals(content.getType())
                    && !content.getName().startsWith(".")
                    && !content.getName().startsWith("_")) {
                directories.add(content);
            }
        }

        return directories;
    }

    private GiteeContent parseContent(JSONObject obj) {
        GiteeContent content = new GiteeContent();
        content.setName(obj.getStr("name"));
        content.setPath(obj.getStr("path"));
        content.setType(obj.getStr("type"));
        content.setSha(obj.getStr("sha"));
        content.setSize(obj.getLong("size"));
        content.setUrl(obj.getStr("url"));
        content.setHtmlUrl(obj.getStr("html_url"));
        content.setDownloadUrl(obj.getStr("download_url"));
        return content;
    }

    /**
     * Gitee 内容对象
     */
    @Data
    public static class GiteeContent {
        private String name;
        private String path;
        private String type;      // "file" 或 "dir"
        private String sha;
        private Long size;
        private String url;
        private String htmlUrl;
        private String downloadUrl;
    }
}
