package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tecbinai.dto.*;
import com.tecbinai.entity.*;
import com.tecbinai.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 热更新服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateService {

    private final UpdateReleaseMapper releaseMapper;
    private final UpdateDeltaMapper deltaMapper;
    private final UpdateReportMapper reportMapper;
    private final LicenseService licenseService;

    // ==================== 更新检查 ====================

    /**
     * 检查更新（核心接口）
     */
    public UpdateCheckResponse checkUpdate(UpdateCheckRequest request) {
        String key = request.getKey().trim();
        String deviceId = request.getDeviceId();
        String appVersion = request.getAppVersion();
        String channel = StringUtils.hasText(request.getChannel()) ? request.getChannel() : "stable";
        String platform = request.getPlatform();
        String arch = request.getArch();

        // 1. 签名验证（如果客户端提供了签名）
        if (StringUtils.hasText(request.getSign())) {
            String signError = licenseService.verifyUpdateRequestSign(
                    key, deviceId, request.getTimestamp(), request.getNonce(), request.getSign());
            if (signError != null) {
                int errorCode = "ERROR_TIMESTAMP_EXPIRED".equals(signError)
                        ? LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED
                        : LicenseVerifyResponse.ERROR_INVALID_SIGN;
                String msg = "ERROR_TIMESTAMP_EXPIRED".equals(signError) ? "请求已过期，请检查系统时间" : "签名验证失败";
                return UpdateCheckResponse.licenseError(errorCode, msg);
            }
        }

        // 2. 验证 license key 有效性（复用 LicenseService 的验证逻辑）
        LicenseValidationResult licenseResult = validateLicenseForUpdate(key, deviceId);
        if (!licenseResult.valid) {
            return UpdateCheckResponse.licenseError(licenseResult.errorCode, licenseResult.errorMessage);
        }

        // 3. 查最新 active 版本
        UpdateRelease latestRelease = getLatestActiveRelease(channel);
        if (latestRelease == null) {
            log.debug("无可用版本: channel={}", channel);
            return UpdateCheckResponse.noUpdate();
        }

        // 4. 比较版本
        if (compareVersion(appVersion, latestRelease.getVersion()) >= 0) {
            return UpdateCheckResponse.noUpdate();
        }

        // 5. 灰度判断
        if (latestRelease.getRolloutPercentage() < 100) {
            int bucket = calculateGrayBucket(deviceId);
            if (bucket >= latestRelease.getRolloutPercentage()) {
                log.debug("未命中灰度: deviceId={}, bucket={}, rollout={}",
                        deviceId.substring(0, Math.min(8, deviceId.length())), bucket, latestRelease.getRolloutPercentage());
                return UpdateCheckResponse.noUpdate();
            }
        }

        // 6. 判断是否有增量包
        UpdateDelta delta = findDelta(latestRelease.getId(), appVersion);

        // 7. 判断是否强制更新
        boolean mandatory = false;
        if (StringUtils.hasText(latestRelease.getMinVersion())) {
            mandatory = compareVersion(appVersion, latestRelease.getMinVersion()) < 0;
        }
        if (Boolean.TRUE.equals(latestRelease.getIsMandatory())) {
            mandatory = true;
        }

        // 8. 构建响应
        UpdateCheckResponse response = new UpdateCheckResponse();
        response.setHasUpdate(true);
        response.setMandatory(mandatory);
        response.setVersion(latestRelease.getVersion());
        response.setBuildTime(latestRelease.getBuildTime() != null
                ? latestRelease.getBuildTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                : null);
        response.setNextCheckAfterSeconds(86400);

        // 更新日志
        Map<String, String> releaseNotes = new LinkedHashMap<>();
        if (StringUtils.hasText(latestRelease.getReleaseNotesZh())) {
            releaseNotes.put("zh-CN", latestRelease.getReleaseNotesZh());
        }
        if (StringUtils.hasText(latestRelease.getReleaseNotesEn())) {
            releaseNotes.put("en-US", latestRelease.getReleaseNotesEn());
        }
        response.setReleaseNotes(releaseNotes.isEmpty() ? null : releaseNotes);

        if (delta != null) {
            // 有增量包 → 热更新
            response.setUpdateType("delta");

            UpdateCheckResponse.DeltaDownload download = new UpdateCheckResponse.DeltaDownload();
            download.setUrl(delta.getUrl());
            download.setSize(delta.getSize());
            download.setSha256(delta.getSha256());
            download.setChecksums(latestRelease.getChecksumsUrl());
            download.setManifest(latestRelease.getManifestUrl());
            response.setDownload(download);
        } else {
            // 没有增量包 → 引导重装
            response.setUpdateType("installer");
            response.setMessage("当前版本过旧，请下载最新安装包重新安装");

            UpdateCheckResponse.InstallerInfo installer = new UpdateCheckResponse.InstallerInfo();
            installer.setWin64(latestRelease.getInstallerWinUrl());
            installer.setMacArm64(latestRelease.getInstallerMacArmUrl());
            installer.setMacX64(latestRelease.getInstallerMacX64Url());
            response.setInstaller(installer);
        }

        log.info("更新检查: key={}, version={} → {}, type={}, mandatory={}",
                maskKey(key), appVersion, latestRelease.getVersion(),
                response.getUpdateType(), mandatory);

        return response;
    }

    // ==================== 结果上报 ====================

    private static final Set<String> VALID_REPORT_STATUS = Set.of("ok", "error", "broken", "redirect_to_installer");
    private static final Set<String> VALID_REPORT_MODE = Set.of("delta", "installer");

    /**
     * 记录更新结果
     */
    public void reportUpdate(UpdateReportRequest request) {
        if (!VALID_REPORT_STATUS.contains(request.getStatus())) {
            throw new IllegalArgumentException("无效的 status: " + request.getStatus());
        }
        if (!VALID_REPORT_MODE.contains(request.getMode())) {
            throw new IllegalArgumentException("无效的 mode: " + request.getMode());
        }

        UpdateReport report = new UpdateReport();
        report.setLicenseKeyHash(sha256(request.getKey()));
        report.setDeviceId(request.getDeviceId());
        report.setFromVersion(request.getFromVersion());
        report.setToVersion(request.getToVersion());
        report.setStatus(request.getStatus());
        report.setMode(request.getMode());
        report.setDurationMs(request.getDurationMs() != null ? request.getDurationMs() : 0);
        report.setDownloadedBytes(request.getDownloadedBytes() != null ? request.getDownloadedBytes() : 0L);
        report.setFilesChanged(request.getFilesChanged() != null ? request.getFilesChanged() : 0);
        report.setErrorMessage(request.getError());
        report.setPlatform(request.getPlatform());
        report.setArch(request.getArch());
        report.setCreatedAt(LocalDateTime.now());

        reportMapper.insert(report);

        log.info("更新上报: device={}, {} → {}, status={}, mode={}",
                request.getDeviceId().substring(0, Math.min(8, request.getDeviceId().length())),
                request.getFromVersion(), request.getToVersion(),
                request.getStatus(), request.getMode());
    }

    // ==================== 版本发布 ====================

    /**
     * 注册新版本（CI/CD 调用）
     */
    @Transactional
    public UpdateRelease publishRelease(UpdatePublishRequest request) {
        // 检查版本是否已存在
        LambdaQueryWrapper<UpdateRelease> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(UpdateRelease::getVersion, request.getVersion());
        if (releaseMapper.selectCount(existWrapper) > 0) {
            throw new IllegalArgumentException("版本 " + request.getVersion() + " 已存在");
        }

        UpdateRelease release = new UpdateRelease();
        release.setVersion(request.getVersion());
        release.setChannel(StringUtils.hasText(request.getChannel()) ? request.getChannel() : "stable");
        release.setBuildTime(parseDateTime(request.getBuildTime()));
        release.setGitCommit(request.getGitCommit());
        release.setChecksumsUrl(request.getChecksumsUrl());
        release.setManifestUrl(request.getManifestUrl());
        release.setInstallerWinUrl(request.getInstallerWinUrl());
        release.setInstallerMacArmUrl(request.getInstallerMacArmUrl());
        release.setInstallerMacX64Url(request.getInstallerMacX64Url());
        release.setRolloutPercentage(request.getRolloutPercentage() != null ? request.getRolloutPercentage() : 10);
        release.setStatus("active");
        release.setIsMandatory(false);
        release.setCreatedAt(LocalDateTime.now());

        // 更新日志
        Map<String, String> notes = request.getReleaseNotes();
        if (notes != null) {
            release.setReleaseNotesZh(notes.get("zh-CN"));
            release.setReleaseNotesEn(notes.get("en-US"));
        }

        releaseMapper.insert(release);

        // 插入增量包记录
        if (request.getDeltas() != null) {
            for (UpdatePublishRequest.DeltaItem deltaItem : request.getDeltas()) {
                UpdateDelta delta = new UpdateDelta();
                delta.setReleaseId(release.getId());
                delta.setFromVersion(deltaItem.getFromVersion());
                delta.setUrl(deltaItem.getUrl());
                delta.setSize(deltaItem.getSize());
                delta.setSha256(deltaItem.getSha256());
                delta.setCreatedAt(LocalDateTime.now());
                deltaMapper.insert(delta);
            }
        }

        log.info("版本发布: version={}, channel={}, rollout={}%, deltas={}",
                release.getVersion(), release.getChannel(), release.getRolloutPercentage(),
                request.getDeltas() != null ? request.getDeltas().size() : 0);

        return release;
    }

    // ==================== 管理接口 ====================

    /**
     * 列出所有版本（分页）
     */
    public IPage<UpdateRelease> listReleases(int page, int size) {
        LambdaQueryWrapper<UpdateRelease> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(UpdateRelease::getCreatedAt);
        return releaseMapper.selectPage(new Page<>(page, size), wrapper);
    }

    /**
     * 获取版本详情（含 delta 列表）
     */
    public Map<String, Object> getReleaseDetail(String version) {
        LambdaQueryWrapper<UpdateRelease> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UpdateRelease::getVersion, version);
        UpdateRelease release = releaseMapper.selectOne(wrapper);
        if (release == null) {
            return null;
        }

        LambdaQueryWrapper<UpdateDelta> deltaWrapper = new LambdaQueryWrapper<>();
        deltaWrapper.eq(UpdateDelta::getReleaseId, release.getId());
        List<UpdateDelta> deltas = deltaMapper.selectList(deltaWrapper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("release", release);
        result.put("deltas", deltas);
        return result;
    }

    /**
     * 调整灰度比例
     */
    public UpdateRelease updateRollout(String version, int percentage) {
        UpdateRelease release = findReleaseByVersion(version);
        if (release == null) return null;

        release.setRolloutPercentage(Math.max(0, Math.min(100, percentage)));
        releaseMapper.updateById(release);

        log.info("灰度调整: version={}, rollout={}%", version, percentage);
        return release;
    }

    /**
     * 暂停推送
     */
    public UpdateRelease suspendRelease(String version) {
        UpdateRelease release = findReleaseByVersion(version);
        if (release == null) return null;

        release.setStatus("suspended");
        releaseMapper.updateById(release);

        log.info("版本暂停: version={}", version);
        return release;
    }

    /**
     * 恢复推送
     */
    public UpdateRelease activateRelease(String version) {
        UpdateRelease release = findReleaseByVersion(version);
        if (release == null) return null;

        release.setStatus("active");
        releaseMapper.updateById(release);

        log.info("版本恢复: version={}", version);
        return release;
    }

    /**
     * 统计概览
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        // 总上报数
        long totalReports = reportMapper.selectCount(null);
        stats.put("totalReports", totalReports);

        // 各状态计数
        for (String status : Arrays.asList("ok", "error", "broken", "redirect_to_installer")) {
            LambdaQueryWrapper<UpdateReport> w = new LambdaQueryWrapper<>();
            w.eq(UpdateReport::getStatus, status);
            stats.put(status + "Count", reportMapper.selectCount(w));
        }

        // 成功率
        if (totalReports > 0) {
            LambdaQueryWrapper<UpdateReport> okWrapper = new LambdaQueryWrapper<>();
            okWrapper.eq(UpdateReport::getStatus, "ok");
            long okCount = reportMapper.selectCount(okWrapper);
            stats.put("successRate", String.format("%.1f%%", (double) okCount / totalReports * 100));
        } else {
            stats.put("successRate", "N/A");
        }

        // 活跃版本数
        LambdaQueryWrapper<UpdateRelease> activeWrapper = new LambdaQueryWrapper<>();
        activeWrapper.eq(UpdateRelease::getStatus, "active");
        stats.put("activeReleases", releaseMapper.selectCount(activeWrapper));

        // 最近 24h 上报
        LambdaQueryWrapper<UpdateReport> recentWrapper = new LambdaQueryWrapper<>();
        recentWrapper.gt(UpdateReport::getCreatedAt, LocalDateTime.now().minusHours(24));
        stats.put("reportsLast24h", reportMapper.selectCount(recentWrapper));

        // 各版本 error 率（最近的活跃版本）
        LambdaQueryWrapper<UpdateRelease> latestWrapper = new LambdaQueryWrapper<>();
        latestWrapper.eq(UpdateRelease::getStatus, "active")
                .orderByDesc(UpdateRelease::getCreatedAt)
                .last("LIMIT 5");
        List<UpdateRelease> latestReleases = releaseMapper.selectList(latestWrapper);
        List<Map<String, Object>> versionStats = new ArrayList<>();
        for (UpdateRelease rel : latestReleases) {
            Map<String, Object> vs = new LinkedHashMap<>();
            vs.put("version", rel.getVersion());
            vs.put("rolloutPercentage", rel.getRolloutPercentage());

            LambdaQueryWrapper<UpdateReport> versionReportWrapper = new LambdaQueryWrapper<>();
            versionReportWrapper.eq(UpdateReport::getToVersion, rel.getVersion());
            long versionTotal = reportMapper.selectCount(versionReportWrapper);
            vs.put("totalReports", versionTotal);

            if (versionTotal > 0) {
                LambdaQueryWrapper<UpdateReport> errorWrapper = new LambdaQueryWrapper<>();
                errorWrapper.eq(UpdateReport::getToVersion, rel.getVersion())
                        .eq(UpdateReport::getStatus, "error");
                long errorCount = reportMapper.selectCount(errorWrapper);

                LambdaQueryWrapper<UpdateReport> brokenWrapper = new LambdaQueryWrapper<>();
                brokenWrapper.eq(UpdateReport::getToVersion, rel.getVersion())
                        .eq(UpdateReport::getStatus, "broken");
                long brokenCount = reportMapper.selectCount(brokenWrapper);

                vs.put("errorRate", String.format("%.1f%%", (double) errorCount / versionTotal * 100));
                vs.put("brokenRate", String.format("%.1f%%", (double) brokenCount / versionTotal * 100));
                vs.put("errorCount", errorCount);
                vs.put("brokenCount", brokenCount);
            } else {
                vs.put("errorRate", "N/A");
                vs.put("brokenRate", "N/A");
            }
            versionStats.add(vs);
        }
        stats.put("versionStats", versionStats);

        return stats;
    }

    // ==================== 内部方法 ====================

    /**
     * 验证 license 用于更新检查（简化版，只检查 key 有效性，不做设备绑定）
     */
    private LicenseValidationResult validateLicenseForUpdate(String key, String deviceId) {
        VerificationKey vk = licenseService.findKeyByValue(key);
        if (vk == null) {
            return LicenseValidationResult.fail(LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, "授权码不存在，请检查输入是否正确");
        }
        if ("revoked".equals(vk.getStatus())) {
            return LicenseValidationResult.fail(LicenseVerifyResponse.ERROR_KEY_REVOKED, "授权码已被撤销");
        }
        if ("exhausted".equals(vk.getStatus())) {
            return LicenseValidationResult.fail(LicenseVerifyResponse.ERROR_KEY_EXHAUSTED, "授权码使用次数已用尽");
        }
        if ("expired".equals(vk.getStatus()) ||
                (vk.getExpiresAt() != null && vk.getExpiresAt().isBefore(LocalDateTime.now()))) {
            return LicenseValidationResult.fail(LicenseVerifyResponse.ERROR_KEY_EXPIRED, "授权已过期，请续费后继续使用");
        }
        return LicenseValidationResult.ok();
    }

    private static class LicenseValidationResult {
        boolean valid;
        int errorCode;
        String errorMessage;

        static LicenseValidationResult ok() {
            LicenseValidationResult r = new LicenseValidationResult();
            r.valid = true;
            return r;
        }

        static LicenseValidationResult fail(int code, String msg) {
            LicenseValidationResult r = new LicenseValidationResult();
            r.valid = false;
            r.errorCode = code;
            r.errorMessage = msg;
            return r;
        }
    }

    /**
     * 获取最新 active 版本（按 semver 排序，而非 created_at）
     */
    private UpdateRelease getLatestActiveRelease(String channel) {
        LambdaQueryWrapper<UpdateRelease> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UpdateRelease::getChannel, channel)
                .eq(UpdateRelease::getStatus, "active");
        List<UpdateRelease> releases = releaseMapper.selectList(wrapper);
        if (releases.isEmpty()) return null;
        releases.sort((a, b) -> compareVersion(b.getVersion(), a.getVersion()));
        return releases.get(0);
    }

    /**
     * 查找增量包
     */
    private UpdateDelta findDelta(Integer releaseId, String fromVersion) {
        LambdaQueryWrapper<UpdateDelta> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UpdateDelta::getReleaseId, releaseId)
                .eq(UpdateDelta::getFromVersion, fromVersion);
        return deltaMapper.selectOne(wrapper);
    }

    private UpdateRelease findReleaseByVersion(String version) {
        LambdaQueryWrapper<UpdateRelease> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UpdateRelease::getVersion, version);
        return releaseMapper.selectOne(wrapper);
    }

    /**
     * 灰度确定性哈希
     * bucket = parseInt(md5(deviceId).substring(0, 8), 16) % 100
     */
    private int calculateGrayBucket(String deviceId) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(deviceId.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                String h = Integer.toHexString(0xff & digest[i]);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return (int) (Long.parseLong(hex.toString(), 16) % 100);
        } catch (Exception e) {
            log.error("灰度哈希计算失败", e);
            return 0;
        }
    }

    /**
     * 版本号比较（复用 LicenseService 的逻辑）
     */
    private int compareVersion(String v1, String v2) {
        String[] parts1 = v1.split("\\.");
        String[] parts2 = v2.split("\\.");
        int length = Math.max(parts1.length, parts2.length);
        for (int i = 0; i < length; i++) {
            int num1 = i < parts1.length ? Integer.parseInt(parts1[i].replaceAll("[^0-9]", "")) : 0;
            int num2 = i < parts2.length ? Integer.parseInt(parts2[i].replaceAll("[^0-9]", "")) : 0;
            if (num1 != num2) return num1 - num2;
        }
        return 0;
    }

    private String sha256(String input) {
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
            log.error("SHA-256 计算失败", e);
            return "";
        }
    }

    private LocalDateTime parseDateTime(String iso8601) {
        try {
            return ZonedDateTime.parse(iso8601).toLocalDateTime();
        } catch (Exception e) {
            return LocalDateTime.parse(iso8601, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
    }

    private String maskKey(String key) {
        if (key == null || key.length() < 10) return "***";
        return key.substring(0, 10) + "***";
    }
}
