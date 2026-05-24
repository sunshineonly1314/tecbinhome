package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.common.SecurityUtil;
import com.tecbinai.dto.*;
import com.tecbinai.entity.SystemNotification;
import com.tecbinai.service.DeviceReportService;
import com.tecbinai.service.LicenseRateLimitService;
import com.tecbinai.service.LicenseService;
import com.tecbinai.service.QrcodeService;
import com.tecbinai.util.RsaSignUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * License 验证控制器 (v1)
 * 
 * API 路径: /api/v1/license
 * 完整路径: https://www.tecbinai.com/api/api/v1/license/...
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/license")
@RequiredArgsConstructor
public class LicenseController {
    
    private final LicenseService licenseService;
    private final LicenseRateLimitService licenseRateLimitService;
    private final DeviceReportService deviceReportService;
    private final QrcodeService qrcodeService;
    private final RsaSignUtil rsaSignUtil;
    
    @Value("${license.admin-key:}")
    private String adminKey;
    
    // ==================== 客户端接口 ====================
    
    /**
     * 验证 License（客户端启动时调用）
     * 
     * POST /api/v1/license/verify
     */
    @PostMapping("/verify")
    public Result<LicenseVerifyResponse> verify(@Valid @RequestBody LicenseVerifyRequest request,
                                                 HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);

        // Open-source mode: client activation is not rejected by key format or rate-limit state.

        String deviceIdShort = request.getDeviceId() != null && request.getDeviceId().length() > 8
            ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId();
        String fingerprintShort = request.getDeviceFingerprint() != null && request.getDeviceFingerprint().length() > 16
            ? request.getDeviceFingerprint().substring(0, 16) + "..." : request.getDeviceFingerprint();

        log.info("License验证请求: key={}, deviceId={}, deviceName={}, fingerprint={}, version={}, osInfo={}, ip={}",
            maskKey(request.getKey()),
            deviceIdShort,
            request.getDeviceName(),
            fingerprintShort,
            request.getAppVersion(),
            request.getOsInfo(),
            clientIp);

        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        if (response.getValid()) {
            licenseRateLimitService.recordVerifySuccess(clientIp);
            log.info("验证成功: key={}, tier={}, daysRemaining={}, boundDevices={}",
                maskKey(request.getKey()),
                response.getLicense() != null ? response.getLicense().getTier() : "N/A",
                response.getLicense() != null ? response.getLicense().getDaysRemaining() : "N/A",
                response.getDevice() != null ? response.getDevice().getBoundDevices() : "N/A");
        } else {
            // 只对可疑的失败类型计入限流（key 不存在、签名错误等）
            // 正常业务失败（过期、设备切换、冷却期）不计入，避免误伤合法用户
            Integer errorCode = response.getErrorCode();
            if (errorCode != null && (
                    errorCode == LicenseVerifyResponse.ERROR_KEY_NOT_FOUND ||
                    errorCode == LicenseVerifyResponse.ERROR_INVALID_SIGN ||
                    errorCode == LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED)) {
                licenseRateLimitService.recordVerifyFailure(clientIp, request.getKey(), request.getDeviceId());
            }
            log.warn("验证失败: key={}, errorCode={}, errorMessage={}, ip={}",
                maskKey(request.getKey()),
                response.getErrorCode(),
                response.getErrorMessage(),
                clientIp);
        }

        return Result.success(response);
    }
    
    /**
     * 激活码升级（升级码 / 扩展包激活）
     *
     * POST /api/v1/license/upgrade
     */
    @PostMapping("/upgrade")
    public Result<LicenseUpgradeResponse> upgrade(@Valid @RequestBody LicenseUpgradeRequest request,
                                                   HttpServletRequest httpRequest) {
        String clientIp = getClientIp(httpRequest);

        // 限流检查（复用 currentKey 的限流维度）
        if (licenseRateLimitService.isAnyBlocked(clientIp, request.getCurrentKey(), request.getDeviceId())) {
            log.warn("Upgrade blocked by rate limit: ip={}, key={}", clientIp, maskKey(request.getCurrentKey()));
            return Result.fail(429, "请求过于频繁，请稍后再试");
        }

        log.info("升级请求: currentKey={}, upgradeKey={}, version={}, ip={}",
            maskKey(request.getCurrentKey()),
            maskKey(request.getUpgradeKey()),
            request.getAppVersion(),
            clientIp);

        LicenseUpgradeResponse response = licenseService.upgradeLicense(request);

        if (Boolean.TRUE.equals(response.getSuccess())) {
            log.info("升级成功: currentKey={}, type={}, {} -> {}",
                maskKey(request.getCurrentKey()),
                response.getUpgradeType(),
                response.getFromTier(),
                response.getToTier());
        } else {
            log.warn("升级失败: currentKey={}, errorCode={}, errorMessage={}",
                maskKey(request.getCurrentKey()),
                response.getErrorCode(),
                response.getErrorMessage());
        }

        return Result.success(response);
    }

    /**
     * 获取/续期短期令牌
     *
     * POST /api/v1/license/token
     * 
     * 短期令牌用于增强授权防护：
     * - 客户端启动时获取令牌（有效期1小时）
     * - 令牌使用服务端私钥签名，客户端无法伪造
     * - 客户端定期检查并续期令牌
     */
    @PostMapping("/token")
    public Result<TokenResponse> getToken(@Valid @RequestBody TokenRequest request) {
        String deviceIdShort = request.getDeviceId() != null && request.getDeviceId().length() > 8 
            ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId();
            
        log.info("令牌请求: key={}, deviceId={}", maskKey(request.getLicenseKey()), deviceIdShort);
        
        TokenResponse response = licenseService.issueToken(request);
        
        if (Boolean.TRUE.equals(response.getSuccess())) {
            log.info("令牌签发成功: key={}, tokenId={}", 
                maskKey(request.getLicenseKey()),
                response.getToken() != null ? response.getToken().getTokenId() : "N/A");
        } else {
            log.warn("令牌签发失败: key={}, errorCode={}, errorMessage={}", 
                maskKey(request.getLicenseKey()),
                response.getErrorCode(), 
                response.getErrorMessage());
        }
        
        return Result.success(response);
    }
    
    /**
     * 心跳接口（客户端定时调用，带签名验证）
     * 
     * POST /api/v1/license/heartbeat
     */
    @PostMapping("/heartbeat")
    public Result<HeartbeatResponse> heartbeat(@Valid @RequestBody HeartbeatRequest request) {
        log.debug("心跳请求: key={}, deviceId={}", maskKey(request.getKey()), 
            request.getDeviceId() != null && request.getDeviceId().length() > 8 
                ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId());
        
        HeartbeatResponse response = licenseService.heartbeat(request);
        
        if (Boolean.TRUE.equals(response.getValid())) {
            log.debug("心跳成功: key={}, daysRemaining={}", maskKey(request.getKey()), response.getDaysRemaining());
        } else {
            log.warn("心跳失败: key={}, errorCode={}, errorMessage={}", 
                maskKey(request.getKey()), response.getErrorCode(), response.getErrorMessage());
        }
        
        return Result.success(response);
    }
    
    /**
     * 设备上报（免费试用版统计）
     * 客户端启动时上报一次，之后每4小时心跳上报
     * 纯统计用途，无需签名验证
     *
     * POST /api/v1/license/device/report
     */
    @PostMapping("/device/report")
    public Result<Void> deviceReport(@Valid @RequestBody DeviceReportRequest request) {
        try {
            deviceReportService.report(request);
        } catch (Exception e) {
            log.warn("设备上报处理异常: deviceId={}, error={}", request.getDeviceId(), e.getMessage());
        }
        return Result.success(null);
    }

    /**
     * 获取绑定设备列表（新版，POST + 签名验证）
     *
     * POST /api/v1/license/devices
     */
    @PostMapping("/devices")
    public Result<DeviceListResponse> getDevicesPost(@Valid @RequestBody DeviceListRequest request) {
        log.debug("获取设备列表: key={}", maskKey(request.getKey()));
        
        DeviceListResponse response = licenseService.getDeviceListWithSign(request);
        if (response == null) {
            return Result.fail(400, "签名验证失败或授权码不存在");
        }
        return Result.success(response);
    }
    
    /**
     * 获取绑定设备列表（兼容旧版，GET 无签名）
     * 
     * GET /api/v1/license/devices?key=xxx&deviceId=xxx
     * @deprecated 请使用 POST /devices 接口
     */
    @GetMapping("/devices")
    public Result<DeviceListResponse> getDevices(
            @RequestParam String key,
            @RequestParam(required = false) String deviceId) {
        
        log.warn("使用了已废弃的 GET /devices 接口，请升级客户端");
        DeviceListResponse response = licenseService.getDeviceList(key, deviceId);
        if (response == null) {
            return Result.fail(404, "授权码不存在");
        }
        return Result.success(response);
    }
    
    /**
     * 解绑设备（带冷却期检查）
     * 
     * POST /api/v1/license/devices/unbind
     */
    @PostMapping("/devices/unbind")
    public Result<DeviceUnbindResponse> unbindDevice(@Valid @RequestBody DeviceUnbindRequest request) {
        log.info("设备解绑请求: key={}, deviceId={}", maskKey(request.getKey()), request.getDeviceId());
        
        DeviceUnbindResponse response = licenseService.unbindDeviceWithCooldown(
            request.getKey(), request.getDeviceId());
        
        if (Boolean.TRUE.equals(response.getSuccess())) {
            log.info("设备解绑成功: key={}, deviceId={}", maskKey(request.getKey()), request.getDeviceId());
            return Result.success(response);
        } else {
            log.warn("设备解绑失败: key={}, errorCode={}, errorMessage={}", 
                maskKey(request.getKey()), response.getErrorCode(), response.getErrorMessage());
            return Result.success(response);  // 业务错误也返回200，错误信息在 response 中
        }
    }
    
    /**
     * 确认设备切换（单设备模式专用）
     * 
     * 当用户在新设备上登录，收到 errorCode=1010 后，
     * 用户确认切换，客户端调用此接口完成设备切换。
     * 
     * POST /api/v1/license/devices/switch
     */
    @PostMapping("/devices/switch")
    public Result<LicenseVerifyResponse> confirmDeviceSwitch(@Valid @RequestBody LicenseVerifyRequest request) {
        String deviceIdShort = request.getDeviceId() != null && request.getDeviceId().length() > 8 
            ? request.getDeviceId().substring(0, 8) + "..." : request.getDeviceId();
            
        log.info("设备切换确认请求: key={}, newDeviceId={}, deviceName={}", 
            maskKey(request.getKey()), 
            deviceIdShort,
            request.getDeviceName());
        
        LicenseVerifyResponse response = licenseService.confirmDeviceSwitch(request);
        
        if (response.getValid()) {
            log.info("设备切换成功: key={}, newDeviceId={}", maskKey(request.getKey()), deviceIdShort);
        } else {
            log.warn("设备切换失败: key={}, errorCode={}, errorMessage={}", 
                maskKey(request.getKey()), response.getErrorCode(), response.getErrorMessage());
        }
        
        return Result.success(response);
    }
    
    /**
     * 通知确认（上报用户对通知的操作）
     * 
     * POST /api/v1/license/notification/ack
     */
    @PostMapping("/notification/ack")
    public Result<Void> acknowledgeNotification(@Valid @RequestBody NotificationAckRequest request) {
        log.debug("通知确认: notificationId={}, action={}", request.getNotificationId(), request.getAction());
        licenseService.acknowledgeNotification(request);
        return Result.success(null);
    }
    
    /**
     * 健康检查接口
     * 
     * GET /api/v1/license/health
     */
    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "ok");
        result.put("timestamp", System.currentTimeMillis());
        result.put("version", "1.0.0");
        return Result.success(result);
    }
    
    /**
     * 获取签名密钥配置（供客户端参考，实际生产中不应暴露）
     * 这里返回签名算法说明，不返回实际密钥
     * 
     * GET /api/v1/license/sign-info
     */
    @GetMapping("/sign-info")
    public Result<Map<String, Object>> getSignInfo() {
        Map<String, Object> result = new HashMap<>();
        result.put("algorithm", "HMAC-SHA256");
        result.put("format", "key|deviceId|timestamp|nonce");
        result.put("timestampValidMs", 300000);  // 5分钟
        result.put("note", "签名密钥请联系管理员获取");
        return Result.success(result);
    }
    
    // ==================== 管理接口 ====================
    
    /**
     * 获取所有通知（管理用）
     * 
     * GET /api/v1/license/admin/notifications
     */
    @GetMapping("/admin/notifications")
    public Result<List<SystemNotification>> getAllNotifications(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey) {
        
        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }
        return Result.success(licenseService.getAllActiveNotifications());
    }
    
    /**
     * 创建新通知（管理用）
     * 
     * POST /api/v1/license/admin/notifications
     */
    @PostMapping("/admin/notifications")
    public Result<SystemNotification> createNotification(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @RequestBody SystemNotification notification) {
        
        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }
        
        SystemNotification created = licenseService.createNotification(notification);
        log.info("创建通知: id={}, type={}, title={}", 
            created.getId(), created.getNotificationType(), created.getTitle());
        
        return Result.success(created);
    }
    
    /**
     * 停用通知（管理用）
     * 
     * PUT /api/v1/license/admin/notifications/{id}/deactivate
     */
    @PutMapping("/admin/notifications/{id}/deactivate")
    public Result<Void> deactivateNotification(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable Long id) {
        
        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }
        
        licenseService.deactivateNotification(id);
        log.info("停用通知: id={}", id);
        return Result.success(null);
    }
    
    /**
     * 生成签名（测试/调试用）
     * 
     * POST /api/v1/license/admin/generate-sign
     */
    @PostMapping("/admin/generate-sign")
    public Result<Map<String, Object>> generateSign(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @RequestBody Map<String, Object> request) {
        
        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }
        
        String key = (String) request.get("key");
        String deviceId = (String) request.get("deviceId");
        Long timestamp = request.get("timestamp") != null 
            ? ((Number) request.get("timestamp")).longValue() 
            : System.currentTimeMillis();
        String nonce = (String) request.get("nonce");
        
        if (nonce == null) {
            nonce = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        
        String sign = licenseService.generateSign(key, deviceId, timestamp, nonce);
        
        Map<String, Object> result = new HashMap<>();
        result.put("key", key);
        result.put("deviceId", deviceId);
        result.put("timestamp", timestamp);
        result.put("nonce", nonce);
        result.put("sign", sign);
        
        return Result.success(result);
    }
    
    // ==================== 群二维码管理接口 ====================

    /**
     * 查询群二维码列表
     *
     * GET /api/v1/license/admin/support-qrcode?groupType=test
     */
    @GetMapping("/admin/support-qrcode")
    public Result<List<SupportQrcodeResponse>> listSupportQrcodes(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @RequestParam(required = false) String groupType) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }
        return Result.success(qrcodeService.listGroups(groupType));
    }

    /**
     * 新增群二维码
     *
     * POST /api/v1/license/admin/support-qrcode
     * Content-Type: multipart/form-data
     */
    @PostMapping("/admin/support-qrcode")
    public Result<SupportQrcodeResponse> createSupportQrcode(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @RequestParam String groupType,
            @RequestParam String groupName,
            @RequestParam("qrcodeImage") MultipartFile imageFile,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(required = false) Integer maxMembers) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        try {
            SupportQrcodeResponse created = qrcodeService.createGroup(
                groupType, groupName, imageFile, sortOrder, maxMembers);
            return Result.success(created);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("新增群二维码失败", e);
            return Result.fail(500, "新增失败: " + e.getMessage());
        }
    }

    /**
     * 更新群二维码
     *
     * PUT /api/v1/license/admin/support-qrcode/{id}
     * Content-Type: multipart/form-data
     */
    @PutMapping("/admin/support-qrcode/{id}")
    public Result<SupportQrcodeResponse> updateSupportQrcode(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable Long id,
            @RequestParam(required = false) String groupName,
            @RequestParam(value = "qrcodeImage", required = false) MultipartFile imageFile,
            @RequestParam(required = false) Boolean isEnabled,
            @RequestParam(required = false) Integer sortOrder,
            @RequestParam(required = false) Integer memberCount,
            @RequestParam(required = false) Integer maxMembers,
            @RequestParam(required = false) String expiredAt) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        try {
            java.time.LocalDateTime expiredAtTime = null;
            if (expiredAt != null && !expiredAt.isEmpty()) {
                expiredAtTime = java.time.LocalDateTime.parse(expiredAt);
            }

            SupportQrcodeResponse updated = qrcodeService.updateGroup(
                id, groupName, imageFile, isEnabled, sortOrder, memberCount, maxMembers, expiredAtTime);
            if (updated == null) {
                return Result.fail(404, "群二维码不存在");
            }
            return Result.success(updated);
        } catch (IllegalArgumentException e) {
            return Result.fail(400, e.getMessage());
        } catch (Exception e) {
            log.error("更新群二维码失败: id={}", id, e);
            return Result.fail(500, "更新失败: " + e.getMessage());
        }
    }

    /**
     * 删除群二维码
     *
     * DELETE /api/v1/license/admin/support-qrcode/{id}
     */
    @DeleteMapping("/admin/support-qrcode/{id}")
    public Result<Void> deleteSupportQrcode(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable Long id) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        boolean deleted = qrcodeService.deleteGroup(id);
        if (!deleted) {
            return Result.fail(404, "群二维码不存在");
        }
        return Result.success(null);
    }

    /**
     * 快捷启用/停用群二维码
     *
     * PATCH /api/v1/license/admin/support-qrcode/{id}/toggle
     */
    @PatchMapping("/admin/support-qrcode/{id}/toggle")
    public Result<SupportQrcodeResponse> toggleSupportQrcode(
            @RequestHeader(value = "X-Admin-Key", required = false) String adminKey,
            @PathVariable Long id) {

        if (!isValidAdminKey(adminKey)) {
            return Result.fail(403, "无权限访问");
        }

        SupportQrcodeResponse toggled = qrcodeService.toggleGroup(id);
        if (toggled == null) {
            return Result.fail(404, "群二维码不存在");
        }
        return Result.success(toggled);
    }

    // ==================== 辅助方法 ====================
    
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Real-IP");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Forwarded-For");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private String maskKey(String key) {
        if (key == null || key.length() < 10) return "***";
        return key.substring(0, 10) + "***";
    }
    
    private boolean isValidAdminKey(String key) {
        return SecurityUtil.constantTimeEquals(this.adminKey, key);
    }
}
