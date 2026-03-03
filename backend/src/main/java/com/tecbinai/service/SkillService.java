package com.tecbinai.service;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tecbinai.dto.PageResult;
import com.tecbinai.dto.SkillDTO;
import com.tecbinai.dto.SkillQueryRequest;
import com.tecbinai.entity.Skill;
import com.tecbinai.entity.SyncState;
import com.tecbinai.mapper.SkillMapper;
import com.tecbinai.mapper.SyncStateMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 技能服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SkillService {

    private final SkillMapper skillMapper;
    private final SyncStateMapper syncStateMapper;
    private final SkillsProxyService skillsProxyService;

    /**
     * 是否启用从 ClawdSkillsProxy 同步技能。
     * 默认开启；测试环境可关闭以避免外网依赖和启动时后台线程干扰。
     */
    @Value("${skills-proxy.enabled:true}")
    private boolean skillsProxyEnabled;

    /**
     * 同步类型标识
     */
    private static final String SYNC_TYPE_SKILLS_PROXY = "skills_proxy";

    /**
     * 应用启动时同步技能
     */
    @PostConstruct
    public void init() {
        if (!skillsProxyEnabled) {
            log.info("SkillsProxy sync disabled (skills-proxy.enabled=false), skipping init sync.");
            return;
        }
        // 异步执行初始同步，避免阻塞启动
        new Thread(() -> {
            try {
                Thread.sleep(5000); // 延迟 5 秒等待应用完全启动
                syncSkillsFromProxy();
            } catch (Exception e) {
                log.error("Initial skill sync failed", e);
            }
        }).start();
    }

    /**
     * 定时同步技能（每小时）
     */
    @Scheduled(fixedDelayString = "${skills-proxy.sync-interval:3600}000")
    public void scheduledSync() {
        if (!skillsProxyEnabled) {
            return;
        }
        log.info("Starting scheduled skill sync from ClawdSkillsProxy...");
        syncSkillsFromProxy();
    }

    /**
     * 从 ClawdSkillsProxy 同步技能到数据库
     */
    @Transactional
    public void syncSkillsFromProxy() {
        log.info("Syncing skills from ClawdSkillsProxy...");

        // 获取上次同步的版本号
        SyncState syncState = getOrCreateSyncState();
        Long lastVersion = syncState.getLastVersion();

        try {
            // 更新同步状态为进行中
            updateSyncStatus(syncState, "IN_PROGRESS", null);

            // 获取索引（支持增量）
            SkillsProxyService.SkillsIndexResponse index = skillsProxyService.getSkillsIndex(lastVersion);

            if (index == null) {
                log.error("Failed to fetch skills index from proxy");
                updateSyncStatus(syncState, "FAILED", "Failed to fetch index");
                return;
            }

            List<SkillsProxyService.SkillMeta> skills = index.getSkills();
            if (skills == null || skills.isEmpty()) {
                log.info("No new skills to sync (current version: {}, server version: {})",
                        lastVersion, index.getGlobalVersion());
                // 即使没有新数据，也更新版本号
                updateSyncState(syncState, index.getGlobalVersion(), 0, "SUCCESS", "No updates");
                return;
            }

            log.info("Found {} skills to sync (lastVersion: {} -> globalVersion: {})",
                    skills.size(), lastVersion, index.getGlobalVersion());

            // 收集需要下载的 skillId（只下载 active 状态的）
            List<String> skillIdsToDownload = skills.stream()
                    .filter(meta -> "active".equals(meta.getStatus()))
                    .map(SkillsProxyService.SkillMeta::getSkillId)
                    .collect(Collectors.toList());

            log.info("Downloading {} active skills...", skillIdsToDownload.size());

            // 批量下载内容
            Map<String, String> skillContents = skillsProxyService.downloadSkills(skillIdsToDownload);
            log.info("Downloaded {} skill contents", skillContents.size());

            int syncCount = 0;
            int sortOrder = getCurrentMaxSortOrder() + 1;

            for (SkillsProxyService.SkillMeta meta : skills) {
                try {
                    if (!"active".equals(meta.getStatus())) {
                        // 非 active 状态的 skill，标记为禁用
                        disableSkillBySkillId(meta.getSkillId());
                        continue;
                    }

                    String content = skillContents.get(meta.getSkillId());
                    Skill skill = parseSkillFromContent(meta, content);
                    if (skill != null) {
                        skill.setSortOrder(sortOrder++);
                        saveOrUpdateSkill(skill);
                        syncCount++;
                    }
                } catch (Exception e) {
                    log.error("Failed to sync skill: {}", meta.getSkillId(), e);
                }
            }

            // 更新同步状态
            updateSyncState(syncState, index.getGlobalVersion(), syncCount, "SUCCESS", null);
            log.info("Skill sync completed. Synced {} skills. Version: {} -> {}",
                    syncCount, lastVersion, index.getGlobalVersion());

        } catch (Exception e) {
            log.error("Failed to sync skills from proxy", e);
            updateSyncStatus(syncState, "FAILED", e.getMessage());
        }
    }

    /**
     * 从内容解析技能
     */
    private Skill parseSkillFromContent(SkillsProxyService.SkillMeta meta, String content) {
        Skill skill = new Skill();
        skill.setSkillId(meta.getSkillId());
        skill.setName(meta.getSkillId());
        skill.setNameEn(meta.getSkillId().toUpperCase().replace("-", " "));
        skill.setIcon("default");
        skill.setType(guessType(meta.getSkillId(), content != null ? content : ""));
        skill.setDifficulty("MEDIUM");
        skill.setRating(4.5);

        if (content != null && !content.isEmpty()) {
            skill.setSummary(extractSummary(content));
            skill.setDescription(content);
            skill.setName(extractTitle(content, meta.getSkillId()));
            skill.setTags(generateTags(meta.getSkillId(), content));
        } else {
            skill.setSummary("技能模块 - " + meta.getSkillId());
            skill.setDescription("");
            skill.setTags("[]");
        }

        skill.setIncludes("[]");
        skill.setUseCases("[]");
        skill.setGiteePath(meta.getPath());
        skill.setLastCommitSha(meta.getSha256()); // 使用 sha256 作为版本标识
        skill.setEnabled(true);

        return skill;
    }

    /**
     * 保存或更新技能
     */
    private void saveOrUpdateSkill(Skill skill) {
        // 先按 skillId 查找，再按 giteePath 查找
        Skill existing = skillMapper.selectBySkillId(skill.getSkillId());
        if (existing == null) {
            existing = skillMapper.selectByGiteePath(skill.getGiteePath());
        }

        if (existing != null) {
            // 检查是否需要更新（通过 sha256 判断，注意处理 null 值）
            String existingSha = existing.getLastCommitSha();
            String newSha = skill.getLastCommitSha();
            boolean needUpdate = (existingSha == null && newSha != null) 
                    || (existingSha != null && !existingSha.equals(newSha));
            
            if (needUpdate) {
                skill.setId(existing.getId());
                skill.setViewCount(existing.getViewCount()); // 保留查看次数
                skill.setSortOrder(existing.getSortOrder()); // 保留排序
                skill.setUpdatedAt(LocalDateTime.now());
                skillMapper.updateById(skill);
                log.info("Updated skill: {}", skill.getSkillId());
            } else {
                log.debug("Skill unchanged: {}", skill.getSkillId());
            }
        } else {
            skill.setViewCount(0);
            skill.setCreatedAt(LocalDateTime.now());
            skill.setUpdatedAt(LocalDateTime.now());
            skill.setDeleted(0);
            skillMapper.insert(skill);
            log.info("Created skill: {}", skill.getSkillId());
        }
    }

    /**
     * 禁用指定 skillId 的技能
     */
    private void disableSkillBySkillId(String skillId) {
        Skill existing = skillMapper.selectBySkillId(skillId);
        if (existing != null && existing.getEnabled()) {
            existing.setEnabled(false);
            existing.setUpdatedAt(LocalDateTime.now());
            skillMapper.updateById(existing);
            log.info("Disabled skill: {}", skillId);
        }
    }

    /**
     * 获取当前最大排序值
     */
    private int getCurrentMaxSortOrder() {
        LambdaQueryWrapper<Skill> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(Skill::getSortOrder);
        wrapper.last("LIMIT 1");
        Skill skill = skillMapper.selectOne(wrapper);
        return skill != null ? skill.getSortOrder() : 0;
    }

    // ==================== 同步状态管理 ====================

    /**
     * 获取或创建同步状态
     */
    private SyncState getOrCreateSyncState() {
        SyncState state = syncStateMapper.selectBySyncType(SYNC_TYPE_SKILLS_PROXY);
        if (state == null) {
            state = new SyncState();
            state.setSyncType(SYNC_TYPE_SKILLS_PROXY);
            state.setLastVersion(null); // null 表示首次同步
            state.setLastSyncCount(0);
            state.setStatus("INIT");
            state.setCreatedAt(LocalDateTime.now());
            state.setUpdatedAt(LocalDateTime.now());
            syncStateMapper.insert(state);
            log.info("Created initial sync state for {}", SYNC_TYPE_SKILLS_PROXY);
        }
        return state;
    }

    /**
     * 更新同步状态
     */
    private void updateSyncState(SyncState state, Long version, int count, String status, String remark) {
        state.setLastVersion(version);
        state.setLastSyncCount(count);
        state.setLastSyncTime(LocalDateTime.now());
        state.setStatus(status);
        state.setRemark(remark);
        state.setUpdatedAt(LocalDateTime.now());
        syncStateMapper.updateById(state);
    }

    /**
     * 仅更新同步状态
     */
    private void updateSyncStatus(SyncState state, String status, String remark) {
        state.setStatus(status);
        state.setRemark(remark);
        state.setUpdatedAt(LocalDateTime.now());
        syncStateMapper.updateById(state);
    }

    // ==================== 查询方法 ====================

    /**
     * 分页查询技能列表
     */
    public PageResult<SkillDTO> querySkills(SkillQueryRequest request) {
        LambdaQueryWrapper<Skill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Skill::getEnabled, true);
        wrapper.eq(Skill::getDeleted, 0);

        // 关键词搜索
        if (StrUtil.isNotBlank(request.getKeyword())) {
            String keyword = "%" + request.getKeyword() + "%";
            wrapper.and(w -> w
                    .like(Skill::getName, keyword)
                    .or().like(Skill::getNameEn, keyword)
                    .or().like(Skill::getSummary, keyword)
                    .or().like(Skill::getDescription, keyword)
                    .or().like(Skill::getTags, keyword)
            );
        }

        // 类型过滤
        if (StrUtil.isNotBlank(request.getType())) {
            wrapper.eq(Skill::getType, request.getType());
        }

        // 难度过滤
        if (StrUtil.isNotBlank(request.getDifficulty())) {
            wrapper.eq(Skill::getDifficulty, request.getDifficulty());
        }

        // 标签过滤
        if (StrUtil.isNotBlank(request.getTag())) {
            wrapper.like(Skill::getTags, request.getTag());
        }

        // 排序
        String sortBy = request.getSortBy();
        boolean isAsc = "asc".equalsIgnoreCase(request.getSortOrder());

        switch (sortBy) {
            case "rating":
                wrapper.orderBy(true, isAsc, Skill::getRating);
                break;
            case "viewCount":
                wrapper.orderBy(true, isAsc, Skill::getViewCount);
                break;
            case "createdAt":
                wrapper.orderBy(true, isAsc, Skill::getCreatedAt);
                break;
            case "updatedAt":
                wrapper.orderBy(true, isAsc, Skill::getUpdatedAt);
                break;
            default:
                wrapper.orderBy(true, isAsc, Skill::getSortOrder);
        }

        // 分页查询
        Page<Skill> page = new Page<>(request.getPage(), request.getPageSize());
        Page<Skill> result = skillMapper.selectPage(page, wrapper);

        // 转换为 DTO
        List<SkillDTO> dtoList = result.getRecords().stream()
                .map(this::toDTO)
                .collect(Collectors.toList());

        return PageResult.of(dtoList, result.getTotal(), request.getPage(), request.getPageSize());
    }

    /**
     * 根据 ID 获取技能详情
     */
    public SkillDTO getSkillById(Long id) {
        Skill skill = skillMapper.selectById(id);
        if (skill == null || skill.getDeleted() == 1 || !skill.getEnabled()) {
            return null;
        }
        return toDTO(skill);
    }

    /**
     * 根据 skillId 获取技能详情
     */
    public SkillDTO getSkillBySkillId(String skillId) {
        Skill skill = skillMapper.selectBySkillId(skillId);
        if (skill == null || !skill.getEnabled()) {
            return null;
        }
        return toDTO(skill);
    }

    /**
     * 增加查看次数
     */
    public void incrementViewCount(Long id) {
        skillMapper.incrementViewCount(id);
    }

    /**
     * 获取所有技能类型
     */
    public List<String> getAllTypes() {
        LambdaQueryWrapper<Skill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Skill::getEnabled, true);
        wrapper.eq(Skill::getDeleted, 0);
        wrapper.select(Skill::getType);
        wrapper.groupBy(Skill::getType);

        return skillMapper.selectList(wrapper).stream()
                .map(Skill::getType)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 获取所有标签
     */
    public List<String> getAllTags() {
        LambdaQueryWrapper<Skill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Skill::getEnabled, true);
        wrapper.eq(Skill::getDeleted, 0);
        wrapper.select(Skill::getTags);

        List<String> allTags = new ArrayList<>();
        skillMapper.selectList(wrapper).forEach(skill -> {
            if (StrUtil.isNotBlank(skill.getTags())) {
                try {
                    JSONArray tags = JSONUtil.parseArray(skill.getTags());
                    tags.forEach(tag -> {
                        String tagStr = tag.toString();
                        if (!allTags.contains(tagStr)) {
                            allTags.add(tagStr);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        });

        return allTags;
    }

    /**
     * 手动触发同步（重置版本号，强制全量同步）
     */
    @CacheEvict(value = {"skills_all", "skills_filters"}, allEntries = true)
    public void manualSync() {
        // 重置版本号，强制全量同步
        SyncState state = getOrCreateSyncState();
        state.setLastVersion(null);
        state.setUpdatedAt(LocalDateTime.now());
        syncStateMapper.updateById(state);
        log.info("Reset sync version for manual full sync");

        syncSkillsFromProxy();
    }

    /**
     * 获取全部技能列表（精简版，用于前端缓存）
     * 缓存1小时
     */
    @Cacheable(value = "skills_all", key = "'all'")
    public List<SkillDTO> getAllSkills() {
        log.info("Loading all skills from database (cache miss)...");
        LambdaQueryWrapper<Skill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Skill::getEnabled, true);
        wrapper.eq(Skill::getDeleted, 0);
        wrapper.orderByAsc(Skill::getSortOrder);

        List<Skill> skills = skillMapper.selectList(wrapper);
        log.info("Loaded {} skills from database", skills.size());

        return skills.stream()
                .map(this::toSimpleDTO)
                .collect(Collectors.toList());
    }

    /**
     * 获取筛选选项（带缓存）
     */
    @Cacheable(value = "skills_filters", key = "'filters'")
    public Map<String, Object> getFiltersWithCache() {
        log.info("Loading filters from database (cache miss)...");
        Map<String, Object> filters = new HashMap<>();
        filters.put("types", getAllTypes());
        filters.put("tags", getAllTags());
        filters.put("difficulties", List.of("BASIC", "MEDIUM", "EXPERT"));
        return filters;
    }

    /**
     * 转换为精简版DTO（不包含完整description）
     */
    private SkillDTO toSimpleDTO(Skill skill) {
        SkillDTO dto = new SkillDTO();
        dto.setId(skill.getId());
        dto.setSkillId(skill.getSkillId());
        dto.setName(skill.getName());
        dto.setNameEn(skill.getNameEn());
        dto.setIcon(skill.getIcon());
        dto.setType(skill.getType());
        dto.setDifficulty(skill.getDifficulty());
        dto.setRating(skill.getRating());
        dto.setViewCount(skill.getViewCount());
        dto.setSummary(skill.getSummary());
        // description 只保留前200字符，减少数据量
        String desc = skill.getDescription();
        dto.setDescription(desc != null && desc.length() > 200 ? desc.substring(0, 200) + "..." : desc);
        dto.setTags(parseJsonArray(skill.getTags()));
        dto.setDownloadUrl(skill.getDownloadUrl());
        return dto;
    }

    // ==================== 辅助方法 ====================

    private SkillDTO toDTO(Skill skill) {
        SkillDTO dto = new SkillDTO();
        BeanUtil.copyProperties(skill, dto, "includes", "useCases", "tags");

        // 解析 JSON 数组字段
        dto.setIncludes(parseJsonArray(skill.getIncludes()));
        dto.setUseCases(parseJsonArray(skill.getUseCases()));
        dto.setTags(parseJsonArray(skill.getTags()));

        return dto;
    }

    private List<String> parseJsonArray(String json) {
        if (StrUtil.isBlank(json)) {
            return new ArrayList<>();
        }
        try {
            JSONArray array = JSONUtil.parseArray(json);
            return array.toList(String.class);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private String extractTitle(String readme, String defaultTitle) {
        // 从 README 中提取标题（# 开头的第一行）
        String[] lines = readme.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (line.startsWith("# ")) {
                return line.substring(2).trim();
            }
        }
        return defaultTitle;
    }

    private String extractSummary(String readme) {
        // 提取第一段作为摘要
        String[] paragraphs = readme.split("\n\n");
        for (String p : paragraphs) {
            p = p.trim();
            if (!p.startsWith("#") && p.length() > 10) {
                return p.length() > 200 ? p.substring(0, 200) + "..." : p;
            }
        }
        return "";
    }

    private String guessType(String name, String content) {
        String lower = (name + " " + content).toLowerCase();
        if (lower.contains("prompt")) {
            return "AI-PROMPT";
        }
        if (lower.contains("agent")) {
            return "AI-AGENT";
        }
        if (lower.contains("workflow") || lower.contains("自动化")) {
            return "WORKFLOW";
        }
        if (lower.contains("enterprise") || lower.contains("企业")) {
            return "ENTERPRISE";
        }
        return "TOOL-KIT";
    }

    private String generateTags(String name, String content) {
        List<String> tags = new ArrayList<>();
        String lower = (name + " " + content).toLowerCase();

        if (lower.contains("ai") || lower.contains("人工智能")) tags.add("AI");
        if (lower.contains("prompt")) tags.add("Prompt");
        if (lower.contains("agent")) tags.add("Agent");
        if (lower.contains("自动化") || lower.contains("automation")) tags.add("自动化");
        if (lower.contains("工具") || lower.contains("tool")) tags.add("工具");

        return JSONUtil.toJsonStr(tags);
    }
}
