package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.entity.User;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.security.CurrentUser;
import com.tecbinai.entity.DailyDeviceStats;
import com.tecbinai.service.DeviceStatsService;
import com.tecbinai.service.UserService;
import com.tecbinai.service.VerificationKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import com.tecbinai.common.SecurityUtil;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理员控制器
 */
@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    
    private final UserService userService;
    private final VerificationKeyService keyService;
    private final DeviceStatsService deviceStatsService;
    
    @Value("${admin.secret:}")
    private String adminSecret;

    @Value("${admin.ops-secret:}")
    private String opsSecret;
    
    private static final String ADMIN_USERNAME = "admin";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    // clawd 正式秘钥：每次 10 个，每日 100 个
    private static final int KEYGEN_BATCH_SIZE = 10;
    private static final int KEYGEN_DAILY_LIMIT = 100;
    // clpro 高级版秘钥：每次 10 个，每日 50 个
    private static final int PROGEN_BATCH_SIZE = 10;
    private static final int PROGEN_DAILY_LIMIT = 50;
    // clteam 团队版秘钥：每次 10 个，每日 50 个
    private static final int TEAMGEN_BATCH_SIZE = 10;
    private static final int TEAMGEN_DAILY_LIMIT = 50;
    // test 测试秘钥：每次最多 10 个，每日 20 个
    private static final int TESTGEN_MAX_BATCH = 10;
    private static final int TESTGEN_DAILY_LIMIT = 20;
    // 升级码/扩展码：每次最多 20 个，每日 100 个
    private static final int UPGRADE_MAX_BATCH = 20;
    private static final int UPGRADE_DAILY_LIMIT = 100;
    
    /**
     * 获取管理后台统计数据
     */
    @GetMapping("/stats")
    public Result<?> getStats(@CurrentUser Long userId) {
        // 验证是否为管理员
        if (!isAdmin(userId)) {
            return Result.fail("无权访问");
        }
        
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userService.countAllUsers());
        stats.put("todayLoginCount", userService.countTodayLoginUsers());
        stats.put("dau", deviceStatsService.countTodayActiveDevices());
        stats.put("mau", deviceStatsService.countMonthActiveDevices());

        return Result.success(stats);
    }
    
    /**
     * 获取今日登录用户列表
     */
    @GetMapping("/today-logins")
    public Result<?> getTodayLogins(@CurrentUser Long userId) {
        // 验证是否为管理员
        if (!isAdmin(userId)) {
            return Result.fail("无权访问");
        }
        
        List<User> users = userService.findTodayLoginUsers();
        List<Map<String, Object>> userList = users.stream()
                .map(this::buildUserInfo)
                .collect(Collectors.toList());
        
        return Result.success(userList);
    }
    
    /**
     * 获取所有用户列表
     */
    @GetMapping("/users")
    public Result<?> getAllUsers(@CurrentUser Long userId) {
        // 验证是否为管理员
        if (!isAdmin(userId)) {
            return Result.fail("无权访问");
        }
        
        List<User> users = userService.findAllUsers();
        List<Map<String, Object>> userList = users.stream()
                .map(this::buildUserInfo)
                .collect(Collectors.toList());
        
        return Result.success(userList);
    }
    
    /**
     * 获取设备活跃趋势数据
     */
    @GetMapping("/device-stats/trend")
    public Result<?> getDeviceStatsTrend(@CurrentUser Long userId,
                                          @RequestParam(defaultValue = "7") int days) {
        if (!isAdmin(userId)) {
            return Result.fail("无权访问");
        }

        if (days < 1 || days > 90) {
            days = 7;
        }

        List<DailyDeviceStats> trend = deviceStatsService.getTrendData(days);

        List<Map<String, Object>> result = trend.stream().map(s -> {
            Map<String, Object> item = new HashMap<>();
            item.put("date", s.getStatDate().toString());
            item.put("dau", s.getDau());
            item.put("mau", s.getMau());
            item.put("totalDevices", s.getTotalDevices());
            return item;
        }).collect(Collectors.toList());

        return Result.success(result);
    }

    /**
     * 手动触发生成今日设备统计快照
     */
    @PostMapping("/device-stats/snapshot")
    public Result<?> triggerSnapshot(@CurrentUser Long userId) {
        if (!isAdmin(userId)) {
            return Result.fail("无权访问");
        }

        deviceStatsService.snapshotDailyStats();
        return Result.success("快照生成成功");
    }

    /**
     * 验证是否为管理员
     */
    private boolean isAdmin(Long userId) {
        return userService.findById(userId)
                .map(user -> ADMIN_USERNAME.equals(user.getUsername()))
                .orElse(false);
    }
    
    /**
     * 构建用户信息（不含密码）
     */
    private Map<String, Object> buildUserInfo(User user) {
        Map<String, Object> info = new HashMap<>();
        info.put("id", user.getId());
        info.put("username", user.getUsername());
        info.put("nickname", user.getNickname());
        info.put("email", user.getEmail());
        info.put("avatar", user.getAvatar());
        info.put("createdAt", user.getCreatedAt() != null ? user.getCreatedAt().format(DATE_FORMATTER) : null);
        info.put("lastLoginAt", user.getLastLoginAt() != null ? user.getLastLoginAt().format(DATE_FORMATTER) : null);
        info.put("hasValidKey", keyService.hasValidKey(user.getId()));
        return info;
    }
    
    /**
     * 通过 adminSecret 生成 clawd 校验码（供 keygen 页面使用）
     * - 每次生成 10 个
     * - 每日最多 100 个
     *
     * 认证方式：优先使用 X-Admin-Secret 请求头，向后兼容 query param
     */
    @GetMapping("/web-generate-clawd-keys")
    public Result<?> webGenerateClawdKeys(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam(required = false) String channel,
            @RequestParam(defaultValue = "10") int count) {
        // 优先使用 header（更安全，不会出现在 URL / access log / referer 中）
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.adminSecret, secret)) {
            log.warn("Invalid adminSecret attempt for clawd-keygen");
            return Result.fail("adminSecret 错误");
        }
        if (count < 1 || count > KEYGEN_BATCH_SIZE * 5) {
            return Result.fail("生成数量须在 1~" + (KEYGEN_BATCH_SIZE * 5) + " 之间");
        }

        try {
            List<VerificationKey> keys = keyService.webGenerateClawdKeys(count, KEYGEN_DAILY_LIMIT, channel);

            List<String> keyValues = keys.stream()
                    .map(VerificationKey::getKeyValue)
                    .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("keys", keyValues);
            result.put("count", keyValues.size());

            log.info("Generated {} clawd keys via web interface (channel={})", keyValues.size(), channel);
            return Result.success(result);
        } catch (IllegalStateException e) {
            log.warn("Web generate keys failed: {}", e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("Web generate keys error", e);
            return Result.fail("生成失败: " + e.getMessage());
        }
    }

    /**
     * 通过 adminSecret 生成 test 测试秘钥（供运营工具页面使用）
     * - 每次最多 10 个，每日最多 20 个
     * - 支持自定义有效期天数（1~3 天）
     */
    @PostMapping("/web-generate-test-keys")
    public Result<?> webGenerateTestKeys(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam(defaultValue = "5") int count,
            @RequestParam(defaultValue = "1") int validDays) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.opsSecret, secret)) {
            log.warn("Invalid adminSecret attempt for test-keygen");
            return Result.fail("adminSecret 错误");
        }

        // 参数校验
        if (count < 1 || count > TESTGEN_MAX_BATCH) {
            return Result.fail("生成数量须在 1~" + TESTGEN_MAX_BATCH + " 之间");
        }
        if (validDays < 1 || validDays > 3) {
            return Result.fail("有效期须在 1~3 天之间");
        }

        try {
            List<VerificationKey> keys = keyService.webGenerateTestKeys(count, TESTGEN_DAILY_LIMIT, validDays);

            List<String> keyValues = keys.stream()
                    .map(VerificationKey::getKeyValue)
                    .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("keys", keyValues);
            result.put("count", keyValues.size());
            result.put("validDays", validDays);

            log.info("Generated {} test keys via web interface (validDays={})", keyValues.size(), validDays);
            return Result.success(result);
        } catch (IllegalStateException e) {
            log.warn("Web generate test keys failed: {}", e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("Web generate test keys error", e);
            return Result.fail("生成失败: " + e.getMessage());
        }
    }

    /**
     * 生成 clpro 高级版秘钥
     */
    @GetMapping("/web-generate-pro-keys")
    public Result<?> webGenerateProKeys(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam(required = false) String channel,
            @RequestParam(defaultValue = "10") int count) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.adminSecret, secret)) {
            log.warn("Invalid adminSecret attempt for pro-keygen");
            return Result.fail("adminSecret 错误");
        }
        if (count < 1 || count > PROGEN_BATCH_SIZE * 5) {
            return Result.fail("生成数量须在 1~" + (PROGEN_BATCH_SIZE * 5) + " 之间");
        }

        try {
            List<VerificationKey> keys = keyService.webGenerateProKeys(count, PROGEN_DAILY_LIMIT, channel);

            List<String> keyValues = keys.stream()
                    .map(VerificationKey::getKeyValue)
                    .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("keys", keyValues);
            result.put("count", keyValues.size());

            log.info("Generated {} pro keys via web interface (channel={})", keyValues.size(), channel);
            return Result.success(result);
        } catch (IllegalStateException e) {
            log.warn("Web generate pro keys failed: {}", e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("Web generate pro keys error", e);
            return Result.fail("生成失败: " + e.getMessage());
        }
    }

    /**
     * 生成 clteam 团队版秘钥
     */
    @GetMapping("/web-generate-team-keys")
    public Result<?> webGenerateTeamKeys(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam(required = false) String channel,
            @RequestParam(defaultValue = "10") int count) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.adminSecret, secret)) {
            log.warn("Invalid adminSecret attempt for team-keygen");
            return Result.fail("adminSecret 错误");
        }
        if (count < 1 || count > TEAMGEN_BATCH_SIZE * 5) {
            return Result.fail("生成数量须在 1~" + (TEAMGEN_BATCH_SIZE * 5) + " 之间");
        }

        try {
            List<VerificationKey> keys = keyService.webGenerateTeamKeys(count, TEAMGEN_DAILY_LIMIT, channel);

            List<String> keyValues = keys.stream()
                    .map(VerificationKey::getKeyValue)
                    .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("keys", keyValues);
            result.put("count", keyValues.size());

            log.info("Generated {} team keys via web interface (channel={})", keyValues.size(), channel);
            return Result.success(result);
        } catch (IllegalStateException e) {
            log.warn("Web generate team keys failed: {}", e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("Web generate team keys error", e);
            return Result.fail("生成失败: " + e.getMessage());
        }
    }

    /**
     * 查询已有渠道列表（供 keygen 页面下拉选择）
     */
    @GetMapping("/channels")
    public Result<?> listChannels(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.adminSecret, secret)) {
            return Result.fail("adminSecret 错误");
        }
        List<String> channels = keyService.listDistinctChannels();
        return Result.success(channels);
    }

    /**
     * 通用激活码生成接口（支持版本码/升级码/扩展码）
     *
     * POST /admin/generate-keys
     *
     * 参数:
     * - type: license / upgrade / addon
     * - prefix: clawd / clpro / test / trial（版本码专用）
     * - fromTier / toTier: basic / pro（升级码专用）
     * - addonType: skills_premium / skills_s1 / skills_s2（扩展码专用）
     * - count: 生成数量
     * - validDays: 有效期天数（升级码/扩展码必填）
     */
    @PostMapping("/generate-keys")
    public Result<?> generateKeys(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam String type,
            @RequestParam(required = false) String prefix,
            @RequestParam(defaultValue = "10") int count,
            @RequestParam(defaultValue = "30") int validDays,
            @RequestParam(required = false) String fromTier,
            @RequestParam(required = false) String toTier,
            @RequestParam(required = false) String addonType) {

        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.opsSecret, secret)) {
            log.warn("Invalid secret attempt for generate-keys");
            return Result.fail("secret 错误");
        }

        if (count < 1 || count > UPGRADE_MAX_BATCH) {
            return Result.fail("生成数量须在 1~" + UPGRADE_MAX_BATCH + " 之间");
        }
        if (validDays < 1 || validDays > 365) {
            return Result.fail("有效期须在 1~365 天之间");
        }

        // 白名单校验
        java.util.Set<String> validTiers = java.util.Set.of("basic", "pro", "team");
        java.util.Set<String> validPrefixes = java.util.Set.of("clawd", "clpro", "clteam", "test", "trial");
        java.util.Set<String> validAddonTypes = java.util.Set.of("skills_premium", "skills_s1", "skills_s2");

        try {
            List<VerificationKey> keys;
            String batchId = "GEN-" + type.toUpperCase() + "-" + System.currentTimeMillis();

            switch (type) {
                case "license":
                    if (prefix == null) prefix = "clawd";
                    if (!validPrefixes.contains(prefix)) {
                        return Result.fail("prefix 必须是 clawd / clpro / test / trial");
                    }
                    keys = keyService.batchGenerateKeys(count, prefix, batchId, null);
                    break;
                case "upgrade":
                    if (fromTier == null || toTier == null) {
                        return Result.fail("升级码需要指定 fromTier 和 toTier");
                    }
                    if (!validTiers.contains(fromTier) || !validTiers.contains(toTier)) {
                        return Result.fail("fromTier/toTier 必须是 basic 或 pro");
                    }
                    if (fromTier.equals(toTier)) {
                        return Result.fail("fromTier 和 toTier 不能相同");
                    }
                    keys = keyService.batchGenerateUpgradeKeys(count, fromTier, toTier, validDays, batchId);
                    break;
                case "addon":
                    if (addonType == null) {
                        return Result.fail("扩展码需要指定 addonType");
                    }
                    if (!validAddonTypes.contains(addonType)) {
                        return Result.fail("addonType 必须是 skills_premium / skills_s1 / skills_s2");
                    }
                    keys = keyService.batchGenerateAddonKeys(count, addonType, validDays, batchId);
                    break;
                default:
                    return Result.fail("type 必须是 license / upgrade / addon");
            }

            List<String> keyValues = keys.stream()
                    .map(VerificationKey::getKeyValue)
                    .collect(Collectors.toList());

            Map<String, Object> result = new HashMap<>();
            result.put("keys", keyValues);
            result.put("count", keyValues.size());
            result.put("type", type);

            log.info("Generated {} {} keys via generate-keys API", keyValues.size(), type);
            return Result.success(result);
        } catch (IllegalStateException e) {
            log.warn("Generate keys failed: {}", e.getMessage());
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            log.error("Generate keys error", e);
            return Result.fail("生成失败: " + e.getMessage());
        }
    }

    /**
     * 封禁/撤销激活码（客户退款场景）
     */
    @PostMapping("/revoke-key")
    public Result<?> revokeKey(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam String keyValue,
            @RequestParam(required = false) String reason) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.opsSecret, secret)) {
            log.warn("Invalid adminSecret attempt for revoke-key");
            return Result.fail("adminSecret 错误");
        }

        String error = keyService.revokeKey(keyValue, reason);
        if (error != null) {
            return Result.fail(error);
        }

        log.info("Revoked key via web tool: {}", keyValue);

        // 返回更新后的激活码信息
        VerificationKey key = keyService.findByKeyValue(keyValue);
        Map<String, Object> result = new HashMap<>();
        result.put("keyValue", key.getKeyValue());
        result.put("status", key.getStatus());
        result.put("revokeReason", key.getRevokeReason());
        return Result.success(result);
    }

    /**
     * 重置激活码设备绑定（解绑所有设备）
     */
    @PostMapping("/reset-device")
    public Result<?> resetDevice(
            @RequestHeader(value = "X-Admin-Secret", required = false) String headerSecret,
            @RequestParam(required = false) String adminSecret,
            @RequestParam String keyValue) {
        String secret = headerSecret != null ? headerSecret : adminSecret;
        if (!SecurityUtil.constantTimeEquals(this.opsSecret, secret)) {
            log.warn("Invalid adminSecret attempt for reset-device");
            return Result.fail("adminSecret 错误");
        }

        String error = keyService.resetDeviceBinding(keyValue);
        if (error != null) {
            return Result.fail(error);
        }

        log.info("Reset device binding via web tool: {}", keyValue);

        Map<String, Object> result = new HashMap<>();
        result.put("keyValue", keyValue);
        result.put("message", "设备解绑成功");
        return Result.success(result);
    }
}
