package com.tecbinai.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.tecbinai.common.Result;
import com.tecbinai.common.SecurityUtil;
import com.tecbinai.dto.UpdatePublishRequest;
import com.tecbinai.entity.UpdateRelease;
import com.tecbinai.service.UpdateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 热更新管理接口
 *
 * CI/CD 发布: POST /admin/api/v1/update/publish  (Bearer Token 鉴权)
 * 运营管理:   /admin/api/v1/update/releases/*    (X-Admin-Key 鉴权)
 */
@Slf4j
@RestController
@RequestMapping("/admin/api/v1/update")
@RequiredArgsConstructor
public class UpdateAdminController {

    private final UpdateService updateService;

    @Value("${license.admin-key:}")
    private String adminKey;

    @Value("${update.admin-token:tecbinai_update_admin_2026}")
    private String adminToken;

    // ==================== CI/CD 发布接口 ====================

    /**
     * 版本发布注册
     *
     * POST /admin/api/v1/update/publish
     * Authorization: Bearer <ADMIN_TOKEN>
     */
    @PostMapping("/publish")
    public Result<Map<String, Object>> publishRelease(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @Valid @RequestBody UpdatePublishRequest request) {

        if (!isValidBearerToken(authorization)) {
            return Result.fail(403, "无权限访问");
        }

        try {
            UpdateRelease release = updateService.publishRelease(request);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("id", release.getId());
            data.put("version", release.getVersion());
            data.put("status", release.getStatus());

            log.info("版本发布成功: version={}, channel={}", release.getVersion(), release.getChannel());
            return Result.success(data);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("版本发布失败", e);
            return Result.fail(500, "发布失败: " + e.getMessage());
        }
    }

    // ==================== 运营管理接口 ====================

    /**
     * 列出所有版本（分页）
     *
     * GET /admin/api/v1/update/releases?page=1&size=20
     */
    @GetMapping("/releases")
    public Result<IPage<UpdateRelease>> listReleases(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        return Result.success(updateService.listReleases(page, size));
    }

    /**
     * 获取版本详情
     *
     * GET /admin/api/v1/update/releases/:version
     */
    @GetMapping("/releases/{version}")
    public Result<Map<String, Object>> getReleaseDetail(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable String version) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        Map<String, Object> detail = updateService.getReleaseDetail(version);
        if (detail == null) {
            return Result.fail(404, "版本不存在");
        }
        return Result.success(detail);
    }

    /**
     * 调整灰度比例
     *
     * PATCH /admin/api/v1/update/releases/:version/rollout
     * Body: { "percentage": 50 }
     */
    @PatchMapping("/releases/{version}/rollout")
    public Result<UpdateRelease> updateRollout(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable String version,
            @RequestBody Map<String, Integer> body) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        Integer percentage = body.get("percentage");
        if (percentage == null) {
            return Result.fail(400, "缺少 percentage 参数");
        }

        UpdateRelease release = updateService.updateRollout(version, percentage);
        if (release == null) {
            return Result.fail(404, "版本不存在");
        }
        return Result.success(release);
    }

    /**
     * 暂停推送（紧急情况）
     *
     * POST /admin/api/v1/update/releases/:version/suspend
     */
    @PostMapping("/releases/{version}/suspend")
    public Result<UpdateRelease> suspendRelease(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable String version) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        UpdateRelease release = updateService.suspendRelease(version);
        if (release == null) {
            return Result.fail(404, "版本不存在");
        }
        return Result.success(release);
    }

    /**
     * 恢复推送
     *
     * POST /admin/api/v1/update/releases/:version/activate
     */
    @PostMapping("/releases/{version}/activate")
    public Result<UpdateRelease> activateRelease(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable String version) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        UpdateRelease release = updateService.activateRelease(version);
        if (release == null) {
            return Result.fail(404, "版本不存在");
        }
        return Result.success(release);
    }

    /**
     * 统计概览
     *
     * GET /admin/api/v1/update/stats
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        return Result.success(updateService.getStats());
    }

    // ==================== 鉴权方法 ====================

    private boolean isValidAdminKey(String key) {
        return SecurityUtil.constantTimeEquals(this.adminKey, key);
    }

    private boolean isValidBearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return false;
        }
        String token = authorization.substring(7).trim();
        return SecurityUtil.constantTimeEquals(this.adminToken, token);
    }
}
