package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.dto.LicenseVerifyResponse.SupportQrcode;
import com.tecbinai.dto.SupportQrcodeApiResponse;
import com.tecbinai.dto.SupportQrcodeResponse;
import com.tecbinai.entity.SupportQrcodeGroup;
import com.tecbinai.mapper.SupportQrcodeGroupMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 二维码管理服务
 *
 * 功能：
 * 1. 从数据库读取群二维码
 * 2. 基于 SHA256(deviceId) 稳定分配二维码
 * 3. 内存缓存（默认5分钟 TTL）
 * 4. 管理后台 CRUD 支持
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QrcodeService {

    private final SupportQrcodeGroupMapper qrcodeGroupMapper;

    @Value("${qrcode.cache-ttl-seconds:300}")
    private long cacheTtlSeconds;

    private static final Set<String> ALLOWED_MIME_TYPES = new HashSet<>(
        Arrays.asList("image/png", "image/jpeg", "image/jpg", "image/webp")
    );

    private static final long MAX_IMAGE_SIZE = 2 * 1024 * 1024; // 2MB

    // 缓存: key = groupType, value = 该类型下所有启用群的预处理列表
    private final ConcurrentHashMap<String, CacheEntry> groupCache = new ConcurrentHashMap<>();

    private static class CacheEntry {
        final List<GroupCacheItem> groups;
        final String version; // 版本号，基于 max(updated_at)
        final long expireAt;

        CacheEntry(List<GroupCacheItem> groups, String version, long ttlMs) {
            this.groups = groups;
            this.version = version;
            this.expireAt = System.currentTimeMillis() + ttlMs;
        }

        boolean isExpired() {
            return System.currentTimeMillis() > expireAt;
        }
    }

    /**
     * 缓存中的群信息（含预转换的 base64 和过期时间）
     */
    private static class GroupCacheItem {
        final String base64DataUrl;
        final String groupName;
        final LocalDateTime expiredAt; // 二维码过期时间（可为 null）

        GroupCacheItem(String base64DataUrl, String groupName, LocalDateTime expiredAt) {
            this.base64DataUrl = base64DataUrl;
            this.groupName = groupName;
            this.expiredAt = expiredAt;
        }
    }

    // ==================== 客户端接口 ====================

    /**
     * 根据 keyType 和 deviceId 选择二维码
     *
     * @param keyType  "test"/"trial" → test 群, "standard" → official 群
     * @param deviceId 设备ID，用于 SHA256 hash 取模保证幂等
     * @return SupportQrcode 对象，没有可用群码时返回 null
     */
    public SupportQrcode pickQrcode(String keyType, String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            log.warn("pickQrcode: deviceId 为空");
            return null;
        }

        // 1. 确定群类型
        String groupType = ("test".equals(keyType) || "trial".equals(keyType)) ? "test" : "official";

        // 2. 获取该类型下所有启用群（带缓存）
        List<GroupCacheItem> groups = getEnabledGroupsCached(groupType);
        if (groups.isEmpty()) {
            log.debug("无可用群二维码: groupType={}", groupType);
            return null;
        }

        // 3. SHA256(deviceId) 前4字节 → uint32 → % 群数量
        int index = (int)(stableHash(deviceId) % groups.size());
        GroupCacheItem selected = groups.get(index);

        log.debug("二维码分配: groupType={}, deviceId={}, index={}/{}, groupName={}",
            groupType, deviceId.substring(0, Math.min(8, deviceId.length())),
            index, groups.size(), selected.groupName);

        // 4. 构建结果
        SupportQrcode qrcode = new SupportQrcode();
        qrcode.setBase64(selected.base64DataUrl);
        qrcode.setGroupName(selected.groupName);
        return qrcode;
    }

    /**
     * 获取启用的群列表（带缓存）
     */
    private List<GroupCacheItem> getEnabledGroupsCached(String groupType) {
        CacheEntry entry = groupCache.get(groupType);
        if (entry != null && !entry.isExpired()) {
            return entry.groups;
        }

        // 查询数据库
        LambdaQueryWrapper<SupportQrcodeGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SupportQrcodeGroup::getGroupType, groupType)
               .eq(SupportQrcodeGroup::getIsEnabled, true)
               .orderByAsc(SupportQrcodeGroup::getSortOrder)
               .orderByAsc(SupportQrcodeGroup::getId);
        List<SupportQrcodeGroup> dbGroups = qrcodeGroupMapper.selectList(wrapper);

        // 预转换 base64
        List<GroupCacheItem> items = dbGroups.stream()
            .filter(g -> g.getQrcodeImage() != null && g.getQrcodeImage().length > 0)
            .map(g -> {
                String base64 = Base64.getEncoder().encodeToString(g.getQrcodeImage());
                String mime = g.getImageMime() != null ? g.getImageMime() : "image/png";
                String dataUrl = String.format("data:%s;base64,%s", mime, base64);
                return new GroupCacheItem(dataUrl, g.getGroupName(), g.getExpiredAt());
            })
            .collect(Collectors.toList());

        // 版本号：基于所有启用群的 max(updated_at)，格式 vYYYYMMDDHHmmss
        String version = computeVersion(dbGroups);

        groupCache.put(groupType, new CacheEntry(items, version, cacheTtlSeconds * 1000));
        log.debug("群二维码缓存刷新: groupType={}, count={}", groupType, items.size());
        return items;
    }

    /**
     * SHA256 稳定 hash
     * 取前 4 字节转 uint32（与需求文档 Python 示例一致：int.from_bytes(h[:4], 'big')）
     * 用 long 保证无符号语义，避免 Math.abs(Integer.MIN_VALUE) 返回负数的 bug
     */
    private long stableHash(String deviceId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(deviceId.getBytes(StandardCharsets.UTF_8));
            // 前4字节转 uint32，用 long 保证 0~0xFFFFFFFF 范围
            return ((long)(digest[0] & 0xFF) << 24)
                 | ((long)(digest[1] & 0xFF) << 16)
                 | ((long)(digest[2] & 0xFF) << 8)
                 | (long)(digest[3] & 0xFF);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 一定存在
            return Math.abs((long) deviceId.hashCode());
        }
    }

    /**
     * 清除所有缓存（管理后台更新后调用）
     */
    public void clearCache() {
        groupCache.clear();
        log.info("群二维码缓存已清除");
    }

    // ==================== 独立二维码接口 ====================

    /**
     * 独立二维码接口：根据 keyType/deviceId 返回二维码，支持版本缓存（304）
     *
     * @param keyType        用户类型
     * @param deviceId       设备ID
     * @param currentVersion 客户端当前缓存版本号（可为 null）
     * @return 响应对象
     */
    public SupportQrcodeApiResponse getQrcodeForApi(String keyType, String deviceId, String currentVersion) {
        if (deviceId == null || deviceId.isEmpty()) {
            return SupportQrcodeApiResponse.fail("deviceId is required");
        }

        String groupType = ("test".equals(keyType) || "trial".equals(keyType)) ? "test" : "official";

        // 获取缓存（含版本号）
        CacheEntry cacheEntry = getOrRefreshCache(groupType);
        if (cacheEntry.groups.isEmpty()) {
            return SupportQrcodeApiResponse.empty();
        }

        // 304 检查：版本未变，客户端使用本地缓存
        if (currentVersion != null && !currentVersion.isEmpty()
                && currentVersion.equals(cacheEntry.version)) {
            return SupportQrcodeApiResponse.notModified();
        }

        // 分配群码
        int index = (int)(stableHash(deviceId) % cacheEntry.groups.size());
        GroupCacheItem selected = cacheEntry.groups.get(index);

        // 构建响应
        SupportQrcodeApiResponse.QrcodeData data = new SupportQrcodeApiResponse.QrcodeData();
        data.setBase64(selected.base64DataUrl);
        data.setGroupName(selected.groupName);
        data.setVersion(cacheEntry.version);

        // 过期时间
        if (selected.expiredAt != null) {
            long expiresAtMs = selected.expiredAt
                .atZone(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli();
            data.setExpiresAt(expiresAtMs);
            long ttl = (expiresAtMs - System.currentTimeMillis()) / 1000;
            data.setTtlSeconds(Math.max(0, ttl));
        }

        log.debug("独立二维码接口: groupType={}, deviceId={}, version={}, groupName={}",
            groupType, deviceId.substring(0, Math.min(8, deviceId.length())),
            cacheEntry.version, selected.groupName);

        return SupportQrcodeApiResponse.success(data);
    }

    /**
     * 获取或刷新缓存，返回 CacheEntry（包含版本号）
     */
    private CacheEntry getOrRefreshCache(String groupType) {
        CacheEntry entry = groupCache.get(groupType);
        if (entry != null && !entry.isExpired()) {
            return entry;
        }
        // 触发刷新
        getEnabledGroupsCached(groupType);
        entry = groupCache.get(groupType);
        if (entry == null) {
            return new CacheEntry(Collections.emptyList(), "v0", 0);
        }
        return entry;
    }

    /**
     * 计算版本号：基于所有群的 max(updated_at)，格式 vYYYYMMDDHHmmss
     */
    private String computeVersion(List<SupportQrcodeGroup> groups) {
        if (groups.isEmpty()) {
            return "v0";
        }
        LocalDateTime maxUpdated = groups.stream()
            .map(SupportQrcodeGroup::getUpdatedAt)
            .filter(Objects::nonNull)
            .max(LocalDateTime::compareTo)
            .orElse(LocalDateTime.now());

        return "v" + maxUpdated.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    // ==================== 管理后台接口 ====================

    /**
     * 查询群二维码列表
     */
    public List<SupportQrcodeResponse> listGroups(String groupType) {
        LambdaQueryWrapper<SupportQrcodeGroup> wrapper = new LambdaQueryWrapper<>();
        if (groupType != null && !groupType.isEmpty()) {
            wrapper.eq(SupportQrcodeGroup::getGroupType, groupType);
        }
        wrapper.orderByAsc(SupportQrcodeGroup::getGroupType)
               .orderByAsc(SupportQrcodeGroup::getSortOrder)
               .orderByAsc(SupportQrcodeGroup::getId);

        return qrcodeGroupMapper.selectList(wrapper).stream()
            .map(this::toResponse)
            .collect(Collectors.toList());
    }

    /**
     * 新增群二维码
     */
    public SupportQrcodeResponse createGroup(String groupType, String groupName,
                                              MultipartFile imageFile, Integer sortOrder,
                                              Integer maxMembers) throws IOException {
        validateImage(imageFile);

        SupportQrcodeGroup group = new SupportQrcodeGroup();
        group.setGroupType(groupType);
        group.setGroupName(groupName);
        group.setQrcodeImage(imageFile.getBytes());
        group.setImageMime(imageFile.getContentType());
        group.setIsEnabled(true);
        group.setSortOrder(sortOrder != null ? sortOrder : 0);
        group.setMaxMembers(maxMembers != null ? maxMembers : 200);
        group.setMemberCount(0);
        group.setCreatedAt(LocalDateTime.now());
        group.setUpdatedAt(LocalDateTime.now());

        qrcodeGroupMapper.insert(group);
        clearCache();

        log.info("新增群二维码: id={}, groupType={}, groupName={}", group.getId(), groupType, groupName);
        return toResponse(group);
    }

    /**
     * 更新群二维码
     */
    public SupportQrcodeResponse updateGroup(Long id, String groupName, MultipartFile imageFile,
                                              Boolean isEnabled, Integer sortOrder,
                                              Integer memberCount, Integer maxMembers,
                                              LocalDateTime expiredAt) throws IOException {
        SupportQrcodeGroup group = qrcodeGroupMapper.selectById(id);
        if (group == null) {
            return null;
        }

        if (groupName != null) {
            group.setGroupName(groupName);
        }
        if (imageFile != null && !imageFile.isEmpty()) {
            validateImage(imageFile);
            group.setQrcodeImage(imageFile.getBytes());
            group.setImageMime(imageFile.getContentType());
        }
        if (isEnabled != null) {
            group.setIsEnabled(isEnabled);
        }
        if (sortOrder != null) {
            group.setSortOrder(sortOrder);
        }
        if (memberCount != null) {
            group.setMemberCount(memberCount);
        }
        if (maxMembers != null) {
            group.setMaxMembers(maxMembers);
        }
        if (expiredAt != null) {
            group.setExpiredAt(expiredAt);
        }
        group.setUpdatedAt(LocalDateTime.now());

        qrcodeGroupMapper.updateById(group);
        clearCache();

        log.info("更新群二维码: id={}, groupName={}", id, group.getGroupName());
        return toResponse(group);
    }

    /**
     * 删除群二维码
     */
    public boolean deleteGroup(Long id) {
        SupportQrcodeGroup group = qrcodeGroupMapper.selectById(id);
        if (group == null) {
            return false;
        }
        qrcodeGroupMapper.deleteById(id);
        clearCache();
        log.info("删除群二维码: id={}, groupName={}", id, group.getGroupName());
        return true;
    }

    /**
     * 快捷启用/停用
     */
    public SupportQrcodeResponse toggleGroup(Long id) {
        SupportQrcodeGroup group = qrcodeGroupMapper.selectById(id);
        if (group == null) {
            return null;
        }
        group.setIsEnabled(!Boolean.TRUE.equals(group.getIsEnabled()));
        group.setUpdatedAt(LocalDateTime.now());
        qrcodeGroupMapper.updateById(group);
        clearCache();

        log.info("切换群二维码状态: id={}, groupName={}, isEnabled={}", id, group.getGroupName(), group.getIsEnabled());
        return toResponse(group);
    }

    // ==================== 内部方法 ====================

    private void validateImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("图片文件不能为空");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new IllegalArgumentException("图片文件不能超过 2MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("仅支持 PNG、JPG、JPEG、WebP 格式图片");
        }
    }

    private SupportQrcodeResponse toResponse(SupportQrcodeGroup group) {
        SupportQrcodeResponse resp = new SupportQrcodeResponse();
        resp.setId(group.getId());
        resp.setGroupType(group.getGroupType());
        resp.setGroupName(group.getGroupName());
        resp.setImageMime(group.getImageMime());
        resp.setIsEnabled(group.getIsEnabled());
        resp.setSortOrder(group.getSortOrder());
        resp.setMemberCount(group.getMemberCount());
        resp.setMaxMembers(group.getMaxMembers());
        resp.setCreatedAt(group.getCreatedAt());
        resp.setUpdatedAt(group.getUpdatedAt());
        resp.setExpiredAt(group.getExpiredAt());

        // 转 base64 data URL
        if (group.getQrcodeImage() != null && group.getQrcodeImage().length > 0) {
            String base64 = Base64.getEncoder().encodeToString(group.getQrcodeImage());
            String mime = group.getImageMime() != null ? group.getImageMime() : "image/png";
            resp.setQrcodeBase64(String.format("data:%s;base64,%s", mime, base64));
        }

        return resp;
    }
}
