package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.PurchasePlanResponse;
import com.tecbinai.entity.PurchasePlan;
import com.tecbinai.entity.SystemConfig;
import com.tecbinai.mapper.PurchasePlanMapper;
import com.tecbinai.mapper.SystemConfigMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurchasePlanService {

    private final PurchasePlanMapper purchasePlanMapper;
    private final SystemConfigMapper systemConfigMapper;
    private final ObjectMapper objectMapper;

    private static final String FALLBACK_URL_KEY = "purchase_plans_fallback_url";
    private static final String DEFAULT_FALLBACK_URL = "https://m.tb.cn/h.7Jaij2B?tk=FT4gU7cFsKQ";

    // 缓存
    private static final long CACHE_TTL_MS = 300_000L; // 5 分钟
    private volatile CacheEntry cache;

    private static final class CacheEntry {
        final PurchasePlanResponse data;
        final long timestamp;

        CacheEntry(PurchasePlanResponse data, long timestamp) {
            this.data = data;
            this.timestamp = timestamp;
        }
    }

    public PurchasePlanResponse getPurchasePlans() {
        CacheEntry entry = cache;
        if (entry != null && System.currentTimeMillis() - entry.timestamp < CACHE_TTL_MS) {
            return entry.data;
        }

        synchronized (this) {
            entry = cache;
            if (entry != null && System.currentTimeMillis() - entry.timestamp < CACHE_TTL_MS) {
                return entry.data;
            }

            PurchasePlanResponse response = loadFromDb();
            cache = new CacheEntry(response, System.currentTimeMillis());
            return response;
        }
    }

    private PurchasePlanResponse loadFromDb() {
        // 查询启用的方案，按 sort_order 升序
        LambdaQueryWrapper<PurchasePlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PurchasePlan::getIsEnabled, true)
               .orderByAsc(PurchasePlan::getSortOrder);
        List<PurchasePlan> plans = purchasePlanMapper.selectList(wrapper);

        PurchasePlanResponse response = new PurchasePlanResponse();
        List<PurchasePlanResponse.PlanItem> items = new ArrayList<>();

        for (PurchasePlan plan : plans) {
            PurchasePlanResponse.PlanItem item = new PurchasePlanResponse.PlanItem();
            item.setId(plan.getPlanId());
            item.setName(plan.getName());
            item.setBadge(plan.getBadge() != null ? plan.getBadge() : "");
            item.setPrice(plan.getPrice());
            item.setPriceNote(plan.getPriceNote() != null ? plan.getPriceNote() : "");
            item.setDescription(plan.getDescription() != null ? plan.getDescription() : "");
            item.setFeatures(parseFeatures(plan.getFeatures()));
            item.setPurchaseUrl(plan.getPurchaseUrl() != null ? plan.getPurchaseUrl() : "");
            item.setHighlight(Boolean.TRUE.equals(plan.getHighlight()));
            items.add(item);
        }

        response.setPlans(items);
        response.setFallbackUrl(getFallbackUrl());

        log.info("从 DB 加载 purchase plans: {} 个方案", items.size());
        return response;
    }

    private List<String> parseFeatures(String featuresJson) {
        if (featuresJson == null || featuresJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(featuresJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("解析 features JSON 失败: {}", featuresJson, e);
            return List.of();
        }
    }

    private String getFallbackUrl() {
        try {
            LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SystemConfig::getConfigKey, FALLBACK_URL_KEY);
            SystemConfig config = systemConfigMapper.selectOne(wrapper);
            if (config != null && config.getConfigValue() != null && !config.getConfigValue().isBlank()) {
                return config.getConfigValue();
            }
        } catch (Exception e) {
            log.warn("获取 fallbackUrl 失败，使用默认值", e);
        }
        return DEFAULT_FALLBACK_URL;
    }
}
