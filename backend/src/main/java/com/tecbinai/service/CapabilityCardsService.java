package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tecbinai.entity.CapabilityCards;
import com.tecbinai.mapper.CapabilityCardsMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 模型能力卡片服务
 *
 * 从 capability_cards 表读取 Python 定时脚本生成的 JSON，
 * 手动缓存 1 小时，减少 DB 查询。
 * 不使用 @Cacheable 是因为它会缓存 null（DB 为空时），
 * 导致数据写入后仍返回 503。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CapabilityCardsService {

    private final CapabilityCardsMapper capabilityCardsMapper;

    private static final long CACHE_TTL_MS = 3600_000L; // 1 小时

    /**
     * 不可变缓存条目 — 保证 json + timestamp 的原子性发布。
     * 两个字段通过单次 volatile 写入同时更新，消除竞态条件。
     */
    private static final class CacheEntry {
        final String json;
        final long timestamp;

        CacheEntry(String json, long timestamp) {
            this.json = json;
            this.timestamp = timestamp;
        }
    }

    private volatile CacheEntry cache;

    /** 防止缓存过期时多线程同时查 DB（thundering herd） */
    private final Object dbLoadLock = new Object();

    /**
     * 获取最新的 capability-cards JSON
     *
     * 不使用 @Cacheable 注解，因为 Spring Cache 默认会缓存 null 值，
     * 导致首次启动（DB 为空）时一旦缓存了 null，后续 1 小时内即使 Python
     * 脚本写入了数据也仍然返回 503。改用手动缓存控制。
     *
     * @return 完整 JSON 字符串（直接透传给客户端），或 null 表示数据未就绪
     */
    public String getLatestCardsJson() {
        // 先查缓存（单次 volatile read 保证原子性）
        CacheEntry entry = cache;
        if (entry != null && System.currentTimeMillis() - entry.timestamp < CACHE_TTL_MS) {
            return entry.json;
        }

        // 加锁防止并发 DB 查询
        synchronized (dbLoadLock) {
            // double-check：可能其他线程已刷新
            entry = cache;
            if (entry != null && System.currentTimeMillis() - entry.timestamp < CACHE_TTL_MS) {
                return entry.json;
            }

            // 查 DB（使用 Page 替代 .last("LIMIT 1")，避免 raw SQL 拼接风险）
            Page<CapabilityCards> page = new Page<>(1, 1);
            LambdaQueryWrapper<CapabilityCards> wrapper = new LambdaQueryWrapper<>();
            wrapper.orderByDesc(CapabilityCards::getPublishedAt);

            Page<CapabilityCards> result = capabilityCardsMapper.selectPage(page, wrapper);
            if (result.getRecords().isEmpty()) {
                log.warn("capability_cards 表为空，数据未就绪");
                return null;  // 不缓存 null，下次请求继续查 DB
            }

            CapabilityCards latest = result.getRecords().get(0);
            log.info("从 DB 加载 capability cards: id={}, cardsCount={}, publishedAt={}",
                    latest.getId(), latest.getCardsCount(), latest.getPublishedAt());

            // 单次 volatile write 原子更新缓存
            cache = new CacheEntry(latest.getCardsJson(), System.currentTimeMillis());
            return cache.json;
        }
    }

    /**
     * 清除缓存（手动刷新时调用）
     */
    public void evictCache() {
        cache = null;
        log.info("capability_cards 缓存已清除");
    }
}
