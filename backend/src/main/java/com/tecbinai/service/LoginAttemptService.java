package com.tecbinai.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 登录尝试限制服务
 * 用于防止暴力破解攻击
 *
 * 双维度限流：
 * - 按用户名：5 次失败锁定 30 分钟
 * - 按 IP：20 次失败锁定 30 分钟（防止撞库攻击：对大量不同用户名尝试）
 */
@Slf4j
@Service
public class LoginAttemptService {

    // 用户名维度
    private static final int MAX_ATTEMPTS_PER_USER = 5;
    private static final int USER_LOCK_DURATION_MINUTES = 30;

    // IP 维度
    private static final int MAX_ATTEMPTS_PER_IP = 20;
    private static final int IP_LOCK_DURATION_MINUTES = 30;

    // 用户名维度：登录失败次数缓存
    private final Cache<String, Integer> userAttemptsCache = Caffeine.newBuilder()
            .expireAfterWrite(USER_LOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(10000)
            .build();

    // 用户名维度：锁定缓存
    private final Cache<String, Long> userLockedCache = Caffeine.newBuilder()
            .expireAfterWrite(USER_LOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(10000)
            .build();

    // IP 维度：登录失败次数缓存
    private final Cache<String, Integer> ipAttemptsCache = Caffeine.newBuilder()
            .expireAfterWrite(IP_LOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(50000)
            .build();

    // IP 维度：锁定缓存
    private final Cache<String, Long> ipLockedCache = Caffeine.newBuilder()
            .expireAfterWrite(IP_LOCK_DURATION_MINUTES, TimeUnit.MINUTES)
            .maximumSize(50000)
            .build();

    /**
     * 检查账户是否被锁定（用户名维度）
     */
    public boolean isLocked(String username) {
        return isLockedInternal(username, userLockedCache, userAttemptsCache, USER_LOCK_DURATION_MINUTES);
    }

    /**
     * 检查 IP 是否被锁定
     */
    public boolean isIpLocked(String ip) {
        return isLockedInternal(ip, ipLockedCache, ipAttemptsCache, IP_LOCK_DURATION_MINUTES);
    }

    /**
     * 获取剩余锁定时间（分钟）- 用户名维度
     */
    public int getRemainingLockMinutes(String username) {
        return getRemainingLockMinutesInternal(username, userLockedCache, USER_LOCK_DURATION_MINUTES);
    }

    /**
     * 获取 IP 剩余锁定时间（分钟）
     */
    public int getIpRemainingLockMinutes(String ip) {
        return getRemainingLockMinutesInternal(ip, ipLockedCache, IP_LOCK_DURATION_MINUTES);
    }

    /**
     * 记录登录失败（同时记录用户名和 IP）
     */
    public void recordFailure(String username) {
        recordFailureForKey(username, userAttemptsCache, userLockedCache, MAX_ATTEMPTS_PER_USER, USER_LOCK_DURATION_MINUTES, "用户");
    }

    /**
     * 记录 IP 登录失败
     */
    public void recordIpFailure(String ip) {
        recordFailureForKey(ip, ipAttemptsCache, ipLockedCache, MAX_ATTEMPTS_PER_IP, IP_LOCK_DURATION_MINUTES, "IP");
    }

    /**
     * 登录成功，清除用户名失败记录（IP 记录不清除，因为可能是共享 IP）
     */
    public void recordSuccess(String username) {
        userAttemptsCache.invalidate(username);
        userLockedCache.invalidate(username);
    }

    /**
     * 获取剩余尝试次数（用户名维度）
     */
    public int getRemainingAttempts(String username) {
        Integer attempts = userAttemptsCache.getIfPresent(username);
        if (attempts == null) {
            return MAX_ATTEMPTS_PER_USER;
        }
        return Math.max(0, MAX_ATTEMPTS_PER_USER - attempts);
    }

    /**
     * 手动解锁账户（管理员功能）
     */
    public void unlock(String username) {
        userAttemptsCache.invalidate(username);
        userLockedCache.invalidate(username);
        log.info("管理员手动解锁用户: {}", username);
    }

    /**
     * 手动解锁 IP（管理员功能）
     */
    public void unlockIp(String ip) {
        ipAttemptsCache.invalidate(ip);
        ipLockedCache.invalidate(ip);
        log.info("管理员手动解锁IP: {}", ip);
    }

    // ==================== 内部方法 ====================

    private boolean isLockedInternal(String key, Cache<String, Long> lockedCache,
                                     Cache<String, Integer> attemptsCache, int lockMinutes) {
        Long lockedAt = lockedCache.getIfPresent(key);
        if (lockedAt != null) {
            long lockExpireTime = lockedAt + (lockMinutes * 60 * 1000L);
            if (System.currentTimeMillis() < lockExpireTime) {
                return true;
            } else {
                lockedCache.invalidate(key);
                attemptsCache.invalidate(key);
            }
        }
        return false;
    }

    private int getRemainingLockMinutesInternal(String key, Cache<String, Long> lockedCache, int lockMinutes) {
        Long lockedAt = lockedCache.getIfPresent(key);
        if (lockedAt != null) {
            long lockExpireTime = lockedAt + (lockMinutes * 60 * 1000L);
            long remaining = lockExpireTime - System.currentTimeMillis();
            if (remaining > 0) {
                return (int) Math.ceil(remaining / 60000.0);
            }
        }
        return 0;
    }

    private void recordFailureForKey(String key, Cache<String, Integer> attemptsCache,
                                     Cache<String, Long> lockedCache, int maxAttempts,
                                     int lockMinutes, String dimension) {
        Integer attempts = attemptsCache.getIfPresent(key);
        if (attempts == null) {
            attempts = 0;
        }
        attempts++;
        attemptsCache.put(key, attempts);

        log.warn("{} {} 登录失败，当前失败次数: {}/{}", dimension, key, attempts, maxAttempts);

        if (attempts >= maxAttempts) {
            lockedCache.put(key, System.currentTimeMillis());
            log.warn("{} {} 登录失败次数过多，已锁定 {} 分钟", dimension, key, lockMinutes);
        }
    }
}
