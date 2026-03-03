package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.entity.RequestNonceLog;
import com.tecbinai.mapper.RequestNonceLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Nonce 记录清理服务
 *
 * request_nonce_log 表用于防重放攻击，但只需保留近期记录。
 * HMAC 时间窗口为 30 分钟，保留 2 小时的数据已有充足安全余量。
 * 每小时清理一次过期记录，防止表无限膨胀。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NonceCleanupService {

    private final RequestNonceLogMapper nonceLogMapper;

    /**
     * 每小时清理超过 2 小时的 nonce 记录
     */
    @Scheduled(fixedDelay = 3600000)  // 1 小时
    public void cleanupExpiredNonces() {
        try {
            LocalDateTime cutoff = LocalDateTime.now().minusHours(2);

            LambdaQueryWrapper<RequestNonceLog> wrapper = new LambdaQueryWrapper<>();
            wrapper.lt(RequestNonceLog::getUsedAt, cutoff);

            int deleted = nonceLogMapper.delete(wrapper);
            if (deleted > 0) {
                log.info("Nonce cleanup: deleted {} expired records (before {})", deleted, cutoff);
            }
        } catch (Exception e) {
            log.error("Nonce cleanup failed", e);
        }
    }
}
