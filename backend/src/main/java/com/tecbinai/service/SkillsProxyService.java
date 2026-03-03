package com.tecbinai.service;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.tecbinai.config.SkillsProxyConfig;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * ClawdSkillsProxy API 对接服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SkillsProxyService {

    private final SkillsProxyConfig config;

    /**
     * 获取技能索引（支持增量）
     *
     * @param sinceVersion 上次同步的版本号，null 表示全量
     * @return 索引响应
     */
    public SkillsIndexResponse getSkillsIndex(Long sinceVersion) {
        String url = config.getIndexUrl();
        if (sinceVersion != null) {
            url += "?sinceVersion=" + sinceVersion;
        }

        log.info("Fetching skills index from proxy: {}", url);

        try {
            HttpResponse response = HttpRequest.get(url)
                    .header("Authorization", config.getAuthHeader())
                    .timeout(30000)
                    .execute();

            if (!response.isOk()) {
                log.error("Skills proxy API error: {} - {}", response.getStatus(), response.body());
                return null;
            }

            // 记录限流信息
            String remaining = response.header("X-RateLimit-Remaining");
            if (remaining != null) {
                log.info("Rate limit remaining: {}", remaining);
            }

            JSONObject result = JSONUtil.parseObj(response.body());
            if (result.getInt("code") != 200) {
                log.error("Skills proxy API error: {}", result.getStr("message"));
                return null;
            }

            JSONObject data = result.getJSONObject("data");
            SkillsIndexResponse indexResponse = new SkillsIndexResponse();
            indexResponse.setGlobalVersion(data.getLong("globalVersion"));
            indexResponse.setTotalCount(data.getInt("totalCount"));

            JSONArray skillsArray = data.getJSONArray("skills");
            List<SkillMeta> skills = new ArrayList<>();
            if (skillsArray != null) {
                for (int i = 0; i < skillsArray.size(); i++) {
                    JSONObject obj = skillsArray.getJSONObject(i);
                    SkillMeta meta = new SkillMeta();
                    meta.setSkillId(obj.getStr("skillId"));
                    meta.setVersion(obj.getLong("version"));
                    meta.setSha256(obj.getStr("sha256"));
                    meta.setSize(obj.getLong("size"));
                    meta.setUpdatedAt(obj.getLong("updatedAt"));
                    meta.setPath(obj.getStr("path"));
                    meta.setStatus(obj.getStr("status"));
                    skills.add(meta);
                }
            }
            indexResponse.setSkills(skills);

            log.info("Fetched skills index: globalVersion={}, totalCount={}, skillsInResponse={}",
                    indexResponse.getGlobalVersion(), indexResponse.getTotalCount(), skills.size());

            return indexResponse;
        } catch (Exception e) {
            log.error("Failed to fetch skills index: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 批量下载技能文件
     *
     * @param skillIds 技能 ID 列表
     * @return Map: skillId -> 文件内容
     */
    public Map<String, String> downloadSkills(List<String> skillIds) {
        if (skillIds == null || skillIds.isEmpty()) {
            return new HashMap<>();
        }

        Map<String, String> result = new HashMap<>();
        int batchSize = config.getBatchSize();

        // 分批处理
        for (int i = 0; i < skillIds.size(); i += batchSize) {
            List<String> batch = skillIds.subList(i, Math.min(i + batchSize, skillIds.size()));
            log.info("Downloading skills batch {}/{}, size={}",
                    (i / batchSize) + 1, (int) Math.ceil((double) skillIds.size() / batchSize), batch.size());

            Map<String, String> batchResult = downloadSkillsBatch(batch);
            result.putAll(batchResult);
        }

        return result;
    }

    /**
     * 下载单批技能
     */
    private Map<String, String> downloadSkillsBatch(List<String> skillIds) {
        Map<String, String> result = new HashMap<>();

        // 单个文件直接下载
        if (skillIds.size() == 1) {
            String content = downloadSingleSkill(skillIds.get(0));
            if (content != null) {
                result.put(skillIds.get(0), content);
            }
            return result;
        }

        String url = config.getDownloadUrl();
        JSONObject body = new JSONObject();
        body.set("ids", skillIds);

        log.info("Batch downloading {} skills via POST", skillIds.size());

        try {
            HttpResponse response = HttpRequest.post(url)
                    .header("Authorization", config.getAuthHeader())
                    .header("Content-Type", "application/json")
                    .body(body.toString())
                    .timeout(120000) // 批量下载可能较慢，2分钟超时
                    .execute();

            if (!response.isOk()) {
                log.error("Skills batch download error: {} - {}", response.getStatus(), response.body());
                // 批量失败时尝试逐个下载
                log.info("Falling back to single download...");
                for (String skillId : skillIds) {
                    String content = downloadSingleSkill(skillId);
                    if (content != null) {
                        result.put(skillId, content);
                    }
                }
                return result;
            }

            // 解析 ZIP 文件
            byte[] zipBytes = response.bodyBytes();
            result = extractSkillsFromZip(zipBytes);
            log.info("Extracted {} skills from ZIP", result.size());

        } catch (Exception e) {
            log.error("Failed to download skills batch: {}", e.getMessage(), e);
            // 批量失败时尝试逐个下载
            log.info("Falling back to single download due to exception...");
            for (String skillId : skillIds) {
                try {
                    String content = downloadSingleSkill(skillId);
                    if (content != null) {
                        result.put(skillId, content);
                    }
                } catch (Exception ex) {
                    log.error("Failed to download skill {}: {}", skillId, ex.getMessage());
                }
            }
        }

        return result;
    }

    /**
     * 下载单个技能文件
     */
    public String downloadSingleSkill(String skillId) {
        String url = config.getSingleFileUrl(skillId);
        log.debug("Downloading single skill: {}", skillId);

        try {
            HttpResponse response = HttpRequest.get(url)
                    .header("Authorization", config.getAuthHeader())
                    .timeout(30000)
                    .execute();

            if (!response.isOk()) {
                log.error("Single skill download error: {} for skillId={}", response.getStatus(), skillId);
                return null;
            }

            return response.body();
        } catch (Exception e) {
            log.error("Failed to download skill {}: {}", skillId, e.getMessage());
            return null;
        }
    }

    /**
     * 从 ZIP 中解析技能文件内容
     */
    private Map<String, String> extractSkillsFromZip(byte[] zipBytes) {
        Map<String, String> result = new HashMap<>();

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (!entry.isDirectory() && entry.getName().endsWith("SKILL.md")) {
                    // 路径格式: skillId/SKILL.md
                    String path = entry.getName();
                    String[] parts = path.split("/");
                    if (parts.length >= 1) {
                        String skillId = parts[0];

                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                        byte[] buffer = new byte[4096];
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            baos.write(buffer, 0, len);
                        }

                        String content = baos.toString(StandardCharsets.UTF_8.name());
                        result.put(skillId, content);
                    }
                }
                zis.closeEntry();
            }
        } catch (Exception e) {
            log.error("Failed to extract skills from zip: {}", e.getMessage(), e);
        }

        return result;
    }

    // ==================== 数据结构 ====================

    /**
     * 技能索引响应
     */
    @Data
    public static class SkillsIndexResponse {
        private Long globalVersion;
        private Integer totalCount;
        private List<SkillMeta> skills;
    }

    /**
     * 技能元数据
     */
    @Data
    public static class SkillMeta {
        private String skillId;
        private Long version;
        private String sha256;
        private Long size;
        private Long updatedAt;
        private String path;
        private String status;
    }
}
