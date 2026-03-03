package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.service.CapabilityCardsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 模型能力卡片端点
 *
 * GET  /api/v1/capability-cards.json — 客户端每 24h 拉取
 * POST /api/v1/capability-cards/refresh — 运维手动刷新缓存
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class CapabilityCardsController {

    private final CapabilityCardsService capabilityCardsService;

    @Value("${capability-cards.admin-token:tecbinai_capcards_admin_2026}")
    private String adminToken;

    /**
     * 获取能力卡片 JSON
     *
     * 客户端完整 URL: https://www.obplugins.cn/api/api/v1/capability-cards.json
     * （Nginx /api/ → Spring context-path /api → controller path）
     *
     * 直接返回原始 JSON 字符串，不做任何解析/序列化，
     * 减少 CPU 开销，保持与 Python 侧生成的 JSON 完全一致。
     */
    @GetMapping(value = "/api/v1/capability-cards.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> getCapabilityCards() {
        String json = capabilityCardsService.getLatestCardsJson();

        if (json == null) {
            log.warn("capability-cards 数据未就绪");
            return ResponseEntity.status(503)
                    .header("Retry-After", "3600")
                    .body("{\"code\":503,\"message\":\"数据未就绪，请稍后重试\"}");
        }

        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                .body(json);
    }

    /**
     * 手动刷新缓存（运维用）
     *
     * 清除缓存，下次 GET 请求会从 DB 重新加载。
     * 适用于 Python 脚本执行后立即让客户端获取最新数据。
     *
     * POST /api/v1/capability-cards/refresh
     * Authorization: Bearer <admin-token>
     */
    @PostMapping("/api/v1/capability-cards/refresh")
    public ResponseEntity<Result<Map<String, Object>>> refreshCache(
            @RequestHeader(value = "Authorization", required = false) String authorization) {

        if (!isValidBearerToken(authorization)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Result.fail(403, "无权限访问"));
        }

        capabilityCardsService.evictCache();

        // 立即触发一次加载以验证数据
        String json = capabilityCardsService.getLatestCardsJson();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("cacheCleared", true);
        data.put("dataAvailable", json != null);

        log.info("capability-cards 缓存已手动刷新, dataAvailable={}", json != null);
        return ResponseEntity.ok(Result.success(data));
    }

    /**
     * 使用常量时间比较防止时序攻击
     */
    private boolean isValidBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        String token = authorization.substring(7).trim();
        return MessageDigest.isEqual(
                adminToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8)
        );
    }
}
