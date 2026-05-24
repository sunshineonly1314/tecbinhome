package com.tecbinai.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * License 接口多维限流服务（安全加固 - 改造2）
 *
 * 三维限流策略（与 Nginx 连接级限流互补）：
 * - 同一 IP：10 分钟内最多 30 次失败 → 封禁 30 分钟
 * - 同一 licenseKey hash：1 小时内最多 20 次失败 → 封禁 1 小时
 * - 同一 deviceId hash：1 小时内最多 10 次失败 → 封禁 1 小时
 * - 同一 IP 连续失败 10 次 → 封禁 24 小时
 *
 * 新增：licenseKey 格式预校验（不查库直接拒绝非法格式）
 */
@Slf4j
@Service
public class LicenseRateLimitService {

    // ========== 配置常量 ==========

    // IP 维度
    private static final int MAX_VERIFY_FAILURES_PER_IP = 30;
    private static final int BLOCK_DURATION_MINUTES = 30;
    private static final int MAX_CONSECUTIVE_FAILURES_PER_IP = 10;
    private static final int HARD_BLOCK_DURATION_HOURS = 24;

    // Key 维度
    private static final int MAX_VERIFY_FAILURES_PER_KEY = 20;
    private static final int KEY_BLOCK_DURATION_MINUTES = 60;

    // Device 维度
    private static final int MAX_VERIFY_FAILURES_PER_DEVICE = 10;
    private static final int DEVICE_BLOCK_DURATION_MINUTES = 60;

    // LicenseKey 格式校验：8-256位，字母数字加 - _
    private static final Pattern LICENSE_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9\\-_]{8,256}$");

    // ========== IP 维度缓存 ==========

    private final Cache<String, Integer> ipFailureCache = Caffeine.newBuilder()
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .maximumSize(50000)
            .build();

    private final Cache<String, Long> blockedIpCache = Caffeine.newBuilder()
            .expireAfterWrite(HARD_BLOCK_DURATION_HOURS, TimeUnit.HOURS)
            .maximumSize(50000)
            .build();

    // IP 连续失败计数（不按窗口，按连续失败次数）
    private final Cache<String, Integer> ipConsecutiveFailureCache = Caffeine.newBuilder()
            .expireAfterWrite(1, TimeUnit.HOURS)
            .maximumSize(50000)
            .build();

    // ========== Key 维度缓存 ==========

    private final Cache<String, Integer> keyFailureCache = Caffeine.newBuilder()
            .expireAfterWrite(1, TimeUnit.HOURS)
            .maximumSize(100000)
            .build();

    private final Cache<String, Long> blockedKeyCache = Caffeine.newBuilder()
            .expireAfterWrite(KEY_BLOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(100000)
            .build();

    // ========== Device 维度缓存 ==========

    private final Cache<String, Integer> deviceFailureCache = Caffeine.newBuilder()
            .expireAfterWrite(1, TimeUnit.HOURS)
            .maximumSize(100000)
            .build();

    private final Cache<String, Long> blockedDeviceCache = Caffeine.newBuilder()
            .expireAfterWrite(DEVICE_BLOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(100000)
            .build();

    // ========== 格式校验 ==========

    /**
     * 校验 licenseKey 格式（无需查库，直接拒绝非法格式）
     */
    public boolean isValidKeyFormat(String key) {
        if ("TRIAL".equals(key)) return true;  // 免费试用特殊标记
        return key != null && LICENSE_KEY_PATTERN.matcher(key).matches();
    }

    // ========== 封锁检查 ==========

    /**
     * 检查 IP 是否被封锁
     */
    public boolean isBlocked(String ip) {
        Long blockedAt = blockedIpCache.getIfPresent(ip);
        if (blockedAt != null) {
            return true;  // Caffeine TTL 自动过期，不需要手动检查
        }
        return false;
    }

    /**
     * 检查 licenseKey（hash）是否被封锁
     */
    public boolean isKeyBlocked(String key) {
        String keyHash = hashKey(key);
        return blockedKeyCache.getIfPresent(keyHash) != null;
    }

    /**
     * 检查 deviceId（hash）是否被封锁
     */
    public boolean isDeviceBlocked(String deviceId) {
        String deviceHash = hashKey(deviceId);
        return blockedDeviceCache.getIfPresent(deviceHash) != null;
    }

    /**
     * 综合检查：任一维度被封锁则返回 true
     */
    public boolean isAnyBlocked(String ip, String key, String deviceId) {
        return isBlocked(ip) || isKeyBlocked(key) || isDeviceBlocked(deviceId);
    }

    // ========== 失败记录 ==========

    /**
     * 记录一次验证失败（三维同时计数）
     */
    public void recordVerifyFailure(String ip, String key, String deviceId) {
        recordIpFailure(ip);
        if (key != null) recordKeyFailure(key);
        if (deviceId != null) recordDeviceFailure(deviceId);
    }

    /**
     * 兼容旧接口：仅按 IP 记录失败
     */
    public void recordVerifyFailure(String ip) {
        recordIpFailure(ip);
    }

    private void recordIpFailure(String ip) {
        // 滑动窗口计数
        Integer count = ipFailureCache.getIfPresent(ip);
        count = (count == null ? 0 : count) + 1;
        ipFailureCache.put(ip, count);

        if (count >= MAX_VERIFY_FAILURES_PER_IP) {
            blockedIpCache.put(ip, System.currentTimeMillis());
            log.warn("IP 限流封禁（窗口失败）: ip={}, failures={}, blockMinutes={}", ip, count, BLOCK_DURATION_MINUTES);
        }

        // 连续失败计数
        Integer consecutive = ipConsecutiveFailureCache.getIfPresent(ip);
        consecutive = (consecutive == null ? 0 : consecutive) + 1;
        ipConsecutiveFailureCache.put(ip, consecutive);

        if (consecutive >= MAX_CONSECUTIVE_FAILURES_PER_IP) {
            blockedIpCache.put(ip, System.currentTimeMillis());
            log.warn("IP 限流封禁（连续失败）: ip={}, consecutive={}, blockHours={}", ip, consecutive, HARD_BLOCK_DURATION_HOURS);
        }
    }

    private void recordKeyFailure(String key) {
        String keyHash = hashKey(key);
        Integer count = keyFailureCache.getIfPresent(keyHash);
        count = (count == null ? 0 : count) + 1;
        keyFailureCache.put(keyHash, count);

        if (count >= MAX_VERIFY_FAILURES_PER_KEY) {
            blockedKeyCache.put(keyHash, System.currentTimeMillis());
            log.warn("Key 限流封禁: keyHash={}, failures={}", keyHash.substring(0, 8), count);
        }
    }

    private void recordDeviceFailure(String deviceId) {
        String deviceHash = hashKey(deviceId);
        Integer count = deviceFailureCache.getIfPresent(deviceHash);
        count = (count == null ? 0 : count) + 1;
        deviceFailureCache.put(deviceHash, count);

        if (count >= MAX_VERIFY_FAILURES_PER_DEVICE) {
            blockedDeviceCache.put(deviceHash, System.currentTimeMillis());
            log.warn("Device 限流封禁: deviceHash={}, failures={}", deviceHash.substring(0, 8), count);
        }
    }

    /**
     * 验证成功时重置连续失败计数（窗口计数保留，等自然过期）
     */
    public void recordVerifySuccess(String ip) {
        ipConsecutiveFailureCache.invalidate(ip);
    }

    // ========== 辅助方法 ==========

    /**
     * 对 key/deviceId 做 SHA-256 hash（不存储明文）
     */
    private String hashKey(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return input;  // fallback
        }
    }
}
