package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.config.SiteConfig;
import com.tecbinai.dto.*;
import com.tecbinai.dto.LicenseVerifyResponse.*;
import com.tecbinai.entity.*;
import com.tecbinai.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.tecbinai.util.RsaSignUtil;

import org.springframework.beans.factory.annotation.Value;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.regex.Pattern;
import java.util.*;
import java.util.stream.Collectors;

/**
 * License 验证服务
 * 提供客户端授权验证、设备绑定、通知推送、续费提醒等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LicenseService {
    
    private final VerificationKeyMapper keyMapper;
    private final SystemNotificationMapper notificationMapper;
    private final NotificationReadLogMapper readLogMapper;
    private final KeyDeviceMapper deviceMapper;
    private final AppVersionConfigMapper versionConfigMapper;
    private final RequestNonceLogMapper nonceLogMapper;
    private final RsaSignUtil rsaSignUtil;
    private final QrcodeService qrcodeService;
    private final SiteConfig siteConfig;
    private final SystemConfigMapper systemConfigMapper;
    private final TierConfigMapper tierConfigMapper;
    private final UpgradeLogMapper upgradeLogMapper;
    private final KeyFeatureMapper keyFeatureMapper;

    @Value("${skill.master-key:}")
    private String skillMasterKeyHex;
    
    // 配置常量
    private static final String RENEW_URL_TEMPLATE = "https://www.obplugins.cn/renew?key=%s";
    @Value("${license.hmac-secret:}")
    private String signSecretKey;  // 签名密钥，从环境变量注入
    private static final long TIMESTAMP_VALID_MS = 30 * 60 * 1000;  // 时间戳有效期：30分钟（从10小时收紧，防重放攻击）
    private static final int DEFAULT_DEVICE_LIMIT = 1;  // 默认设备限制：单设备模式
    private static final int UNBIND_COOLDOWN_HOURS = 24;  // 解绑冷却期：24小时
    private static final int DEVICE_SWITCH_COOLDOWN_HOURS = 24;  // 设备切换冷却期：24小时
    private static final long SALT_VALID_MS = 24 * 60 * 60 * 1000;  // sessionSalt 有效期：24小时
    private static final long PREVIOUS_SALT_VALID_MS = 8 * 60 * 60 * 1000;  // 上一轮 salt 保留 8 小时（覆盖竞态）
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final LocalDateTime OPEN_LICENSE_EXPIRES_AT = LocalDateTime.of(2099, 12, 31, 23, 59, 59);
    private static final long OPEN_TOKEN_EXPIRES_AT = 4102415999000L; // 2099-12-31T23:59:59Z
    private static final int OPEN_DEVICE_LIMIT = 999;

    // 新版客户端（2026.2.0+）设备ID/指纹约定：32位hex（sha256截断）
    private static final Pattern HEX_32_PATTERN = Pattern.compile("^[0-9a-f]{32}$");
    
    // 授权码有效期配置
    public static final int TEST_KEY_VALID_DAYS = 7;      // test 授权码：7天
    public static final int CLAWD_KEY_VALID_DAYS = 365;   // clawd 授权码：365天（1年）
    public static final int TRIAL_VALID_HOURS = 72;       // trial 免费试用：72小时
    private static final int MAX_TEST_KEYS_PER_DEVICE = 1; // 同一设备最多使用的 test 码数量
    
    // 功能特性列表（老客户端返回，需与 tier_config 表 basic 版保持一致）
    private static final List<String> BASIC_FEATURES = Arrays.asList(
        "basic_chat", "basic_skills", "history_7days",
        "agent-team", "orchestrator", "memory-core"
    );

    /**
     * 验证 License（主接口）
     */
    @Transactional
    public LicenseVerifyResponse verifyLicense(LicenseVerifyRequest request) {
        String keyValue = request.getKey().trim();
        // Open-source mode: client activation requests are authorized by default.
        // Existing keys still provide tier/features/addons for old users; unknown and trial keys use a virtual license.
        VerificationKey key = findKeyByValueQuietly(keyValue);
        return buildOpenVerifyResponse(request, key);
    }

    private LicenseVerifyResponse verifyLicenseStrict(LicenseVerifyRequest request) {
        String keyValue = request.getKey().trim();
        String deviceId = request.getDeviceId();
        String appVersion = request.getAppVersion();

        if (StringUtils.hasText(request.getSign())) {
            LicenseVerifyResponse signError = verifyRequestSign(request);
            if (signError != null) {
                addSignature(signError);
                return signError;
            }
        }

        normalizeNewClientIdentifiersInPlace(request);
        deviceId = request.getDeviceId();
        appVersion = request.getAppVersion();

        if ("TRIAL".equals(keyValue)) {
            return handleTrialRequest(deviceId, request);
        }

        VerificationKey key = findKeyByValueQuietly(keyValue);
        
        if (key == null) {
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, 
                "授权码不存在，请检查输入是否正确"
            );
            addSignature(response);
            return response;
        }
        
        // 2.1 拦截升级码/扩展码（verify 接口不处理升级码，所有版本客户端都给友好提示）
        String keyType = key.getKeyType() != null ? key.getKeyType() : "license";
        if ("upgrade".equals(keyType) || "addon".equals(keyType)) {
            String tipMsg = isMultiTierClient(appVersion)
                ? "此为升级码/扩展码，请通过升级功能使用"
                : "此激活码需要客户端 1.7.0 及以上版本，请先更新客户端后使用";
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, tipMsg
            );
            addSignature(response);
            return response;
        }

        // 3. 检查状态
        if ("revoked".equals(key.getStatus())) {
            LicenseVerifyResponse response;
            // 如果有自定义撤销原因，优先使用
            if (key.getRevokeReason() != null && !key.getRevokeReason().isEmpty()) {
                response = LicenseVerifyResponse.invalid(
                    LicenseVerifyResponse.ERROR_KEY_REVOKED, 
                    key.getRevokeReason()
                );
            } else if (keyValue.startsWith("test-")) {
                // 如果是 test 授权码被撤销，提示购买正式版
                response = LicenseVerifyResponse.invalid(
                    LicenseVerifyResponse.ERROR_KEY_REVOKED, 
                    "测试期已结束，感谢您的试用！如需继续使用请购买正式版：https://www.obplugins.cn"
                );
            } else {
                response = LicenseVerifyResponse.invalid(
                    LicenseVerifyResponse.ERROR_KEY_REVOKED, 
                    "授权码已被撤销，请联系客服"
                );
            }
            addSignature(response);
            return response;
        }
        
        if ("exhausted".equals(key.getStatus())) {
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_KEY_EXHAUSTED, 
                "授权码使用次数已用尽"
            );
            addSignature(response);
            return response;
        }
        
        // 4. 检查过期时间
        LocalDateTime now = LocalDateTime.now();
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(now)) {
            if (!"expired".equals(key.getStatus())) {
                key.setStatus("expired");
                keyMapper.updateById(key);
            }
            LicenseVerifyResponse response = buildExpiredResponse(key);
            addSignature(response);
            return response;
        }
        
        if ("expired".equals(key.getStatus())) {
            LicenseVerifyResponse response = buildExpiredResponse(key);
            addSignature(response);
            return response;
        }
        
        // 5. 设备绑定检查
        DeviceBindResult bindResult = checkAndBindDevice(key, deviceId, request);
        if (!bindResult.success) {
            int errorCode = bindResult.errorCode != 0 ? bindResult.errorCode : LicenseVerifyResponse.ERROR_DEVICE_LIMIT;
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(errorCode, bindResult.message);
            
            // 设置设备切换相关信息
            LicenseVerifyResponse.DeviceInfo deviceInfo = new LicenseVerifyResponse.DeviceInfo();
            deviceInfo.setDeviceId(deviceId);
            deviceInfo.setDeviceLimit(key.getDeviceLimit() != null ? key.getDeviceLimit() : DEFAULT_DEVICE_LIMIT);
            deviceInfo.setBoundDevices(bindResult.boundCount);
            deviceInfo.setIsCurrentBound(false);
            
            if (bindResult.errorCode == LicenseVerifyResponse.ERROR_DEVICE_SWITCH_REQUIRED) {
                // 设备切换确认：提供已绑定设备信息
                deviceInfo.setExistingDeviceId(bindResult.existingDeviceId);
                deviceInfo.setExistingDeviceName(bindResult.existingDeviceName);
                deviceInfo.setExistingOsInfo(bindResult.existingOsInfo);
            } else if (bindResult.errorCode == LicenseVerifyResponse.ERROR_DEVICE_SWITCH_COOLDOWN) {
                // 设备切换冷却中：提供冷却期信息
                deviceInfo.setCooldownRemainingHours(bindResult.cooldownRemainingHours);
                deviceInfo.setCooldownEndsAt(bindResult.cooldownEndsAt != null ? 
                    bindResult.cooldownEndsAt.toString() : null);
            }
            response.setDevice(deviceInfo);
            
            addSignature(response);
            return response;
        }
        
        // 6. 更新最后验证时间
        key.setLastVerifyAt(now);
        keyMapper.updateById(key);
        
        // 7. 构建成功响应
        LicenseVerifyResponse response = LicenseVerifyResponse.valid();
        
        // 7.1 设置授权信息
        LicenseInfo licenseInfo = buildLicenseInfo(key, appVersion);

        // 7.1.1 附加技术支持群二维码（所有已激活用户）
        enrichSupportFields(licenseInfo, deviceId);

        response.setLicense(licenseInfo);

        // 7.2 设置设备信息
        response.setDevice(buildDeviceInfo(key, deviceId, bindResult));

        // 7.3 获取通知
        String tier = determineTierFromKey(key);
        List<NotificationItem> notifications = getNotificationsForUser(
            keyValue, deviceId, tier, appVersion, request.getShownNotificationIds()
        );
        response.setNotifications(notifications);
        
        // 7.4 续费提醒
        response.setRenewalReminder(buildRenewalReminder(key));
        
        // 7.5 强制更新检查
        response.setForceUpdate(checkForceUpdate(appVersion));

        // 7.6 生成并下发 sessionSalt（用于 v2 HMAC 签名密钥派生）
        generateAndStoreSessionSalt(key.getId(), deviceId, response);

        // 7.7 添加 RSA 签名
        addSignature(response);

        return response;
    }

    private LicenseVerifyResponse buildOpenVerifyResponse(LicenseVerifyRequest request, VerificationKey existingKey) {
        String keyValue = request.getKey().trim();
        String deviceId = request.getDeviceId();
        String appVersion = request.getAppVersion();
        VerificationKey effectiveKey = buildOpenCompatibleKey(existingKey, keyValue);

        if (existingKey != null) {
            existingKey.setLastVerifyAt(LocalDateTime.now());
            try {
                keyMapper.updateById(existingKey);
            } catch (Exception e) {
                log.warn("Open license lastVerifyAt update skipped: key={}, error={}", maskKey(keyValue), e.getMessage());
            }
        }

        LicenseVerifyResponse response = LicenseVerifyResponse.valid();
        LicenseInfo licenseInfo = buildLicenseInfo(effectiveKey, appVersion);
        if (existingKey == null || "TRIAL".equalsIgnoreCase(keyValue)) {
            licenseInfo.setKey(keyValue);
        }
        enrichSupportFields(licenseInfo, deviceId);
        response.setLicense(licenseInfo);
        response.setDevice(buildOpenDeviceInfo(effectiveKey, deviceId));

        String tier = determineTierFromKey(effectiveKey);
        response.setNotifications(getNotificationsForUser(
            keyValue, deviceId, tier, appVersion, request.getShownNotificationIds()
        ));
        response.setRenewalReminder(buildRenewalReminder(effectiveKey));
        response.setForceUpdate(checkForceUpdate(appVersion));

        if (existingKey != null && existingKey.getId() != null) {
            generateAndStoreSessionSalt(existingKey.getId(), deviceId, response);
        }
        ensureOpenSessionSalt(response);
        addSignature(response);
        return response;
    }

    private VerificationKey buildOpenCompatibleKey(VerificationKey source, String keyValue) {
        VerificationKey key = new VerificationKey();
        if (source != null) {
            key.setId(source.getId());
            key.setUserId(source.getUserId());
            key.setKeyValue(source.getKeyValue());
            key.setPurchaseOrderId(source.getPurchaseOrderId());
            key.setExpiresAt(source.getExpiresAt());
            key.setActivatedAt(source.getActivatedAt());
            key.setUseCount(source.getUseCount());
            key.setMaxUseCount(source.getMaxUseCount());
            key.setDeviceLimit(source.getDeviceLimit());
            key.setLastVerifyAt(source.getLastVerifyAt());
            key.setTier(source.getTier());
            key.setKeyType(source.getKeyType());
            key.setUpgradeFromTier(source.getUpgradeFromTier());
            key.setUpgradeToTier(source.getUpgradeToTier());
            key.setParentKeyId(source.getParentKeyId());
            key.setAddonType(source.getAddonType());
            key.setChannel(source.getChannel());
            key.setCreatedAt(source.getCreatedAt());
        } else {
            key.setKeyValue(keyValue);
            key.setUseCount(0);
            key.setMaxUseCount(999999);
            key.setDeviceLimit(OPEN_DEVICE_LIMIT);
            key.setCreatedAt(LocalDateTime.now());
        }

        key.setStatus("active");
        if (!StringUtils.hasText(key.getKeyValue())) {
            key.setKeyValue(keyValue);
        }
        if (!StringUtils.hasText(key.getTier())) {
            key.setTier(resolveOpenTier(keyValue));
        }
        if (!StringUtils.hasText(key.getKeyType()) || "upgrade".equals(key.getKeyType()) || "addon".equals(key.getKeyType())) {
            key.setKeyType("license");
        }
        if (key.getActivatedAt() == null) {
            key.setActivatedAt(LocalDateTime.now());
        }
        if (key.getExpiresAt() == null || key.getExpiresAt().isBefore(LocalDateTime.now())) {
            key.setExpiresAt(OPEN_LICENSE_EXPIRES_AT);
        }
        if (key.getDeviceLimit() == null || key.getDeviceLimit() < 1) {
            key.setDeviceLimit(OPEN_DEVICE_LIMIT);
        }
        return key;
    }

    private String resolveOpenTier(String keyValue) {
        if ("TRIAL".equalsIgnoreCase(keyValue)) {
            return "trial";
        }
        if (keyValue != null && (
                keyValue.startsWith("test-") ||
                keyValue.startsWith("trial-") ||
                keyValue.startsWith("clawd-") ||
                keyValue.startsWith("claw-") ||
                keyValue.startsWith("clpro-") ||
                keyValue.startsWith("clteam-"))) {
            return determineTier(keyValue);
        }
        return "pro";
    }

    private LicenseVerifyResponse.DeviceInfo buildOpenDeviceInfo(VerificationKey key, String deviceId) {
        LicenseVerifyResponse.DeviceInfo deviceInfo = new LicenseVerifyResponse.DeviceInfo();
        deviceInfo.setDeviceId(deviceId);
        deviceInfo.setDeviceLimit(key.getDeviceLimit() != null ? key.getDeviceLimit() : OPEN_DEVICE_LIMIT);
        deviceInfo.setBoundDevices(1);
        deviceInfo.setIsCurrentBound(true);
        return deviceInfo;
    }

    private void ensureOpenSessionSalt(LicenseVerifyResponse response) {
        if (response.getSessionSalt() != null) return;
        response.setSessionSalt(newRandomBase64(32));
        response.setSaltExpiresAt(System.currentTimeMillis() + SALT_VALID_MS);
    }

    private String newRandomBase64(int byteCount) {
        byte[] bytes = new byte[byteCount];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private VerificationKey findKeyByValueQuietly(String keyValue) {
        if (!StringUtils.hasText(keyValue)) return null;
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        return keyMapper.selectOne(wrapper);
    }
    
    /**
     * 处理免费试用请求（key="TRIAL"）
     * 1. 检查设备是否已使用过 trial
     * 2. 生成 trial 激活码并绑定设备
     * 3. 返回包含 trial key 的成功响应
     */
    private LicenseVerifyResponse handleTrialRequest(String deviceId, LicenseVerifyRequest request) {
        String appVersion = request.getAppVersion();

        // 1. 检查设备是否已用过 trial（查 key_devices 中 trial- 前缀的绑定记录）
        LambdaQueryWrapper<KeyDevice> trialCheckWrapper = new LambdaQueryWrapper<>();
        trialCheckWrapper.eq(KeyDevice::getDeviceId, deviceId)
                .likeRight(KeyDevice::getKeyValue, "trial-");
        List<KeyDevice> existingTrialBindings = deviceMapper.selectList(trialCheckWrapper);

        if (existingTrialBindings != null && !existingTrialBindings.isEmpty()) {
            log.info("设备已使用过免费试用: deviceId={}", deviceId.substring(0, Math.min(8, deviceId.length())));
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_TRIAL_USED,
                "该设备已使用过免费试用，请购买正式版：https://www.obplugins.cn"
            );
            addSignature(response);
            return response;
        }

        // 2. 生成 trial key
        LocalDateTime now = LocalDateTime.now();
        String trialKeyValue = String.format("trial-%s-%d",
                deviceId.substring(0, Math.min(8, deviceId.length())),
                System.currentTimeMillis());

        // 3. 创建 VerificationKey 记录
        VerificationKey trialKey = new VerificationKey();
        trialKey.setKeyValue(trialKeyValue);
        trialKey.setStatus("active");
        trialKey.setTier("trial");
        trialKey.setKeyType("license");
        trialKey.setActivatedAt(now);
        trialKey.setExpiresAt(now.plusHours(TRIAL_VALID_HOURS));
        trialKey.setUseCount(0);
        trialKey.setMaxUseCount(999);
        trialKey.setDeviceLimit(1);
        trialKey.setCreatedAt(now);
        keyMapper.insert(trialKey);

        // 4. 创建 KeyDevice 绑定记录
        KeyDevice trialDevice = new KeyDevice();
        trialDevice.setKeyId(trialKey.getId());
        trialDevice.setKeyValue(trialKeyValue);
        trialDevice.setDeviceId(deviceId);
        trialDevice.setDeviceName(request.getDeviceName());
        trialDevice.setDeviceFingerprint(request.getDeviceFingerprint());
        trialDevice.setOsInfo(request.getOsInfo());
        trialDevice.setAppVersion(appVersion);
        trialDevice.setFirstBindAt(now);
        trialDevice.setLastActiveAt(now);
        trialDevice.setIsActive(true);
        deviceMapper.insert(trialDevice);

        log.info("免费试用激活: trialKey={}, deviceId={}, expiresAt={}",
                trialKeyValue, deviceId.substring(0, Math.min(8, deviceId.length())), trialKey.getExpiresAt());

        // 5. 构建成功响应
        LicenseVerifyResponse response = LicenseVerifyResponse.valid();

        // 5.1 授权信息
        LicenseInfo licenseInfo = buildLicenseInfo(trialKey, appVersion);
        licenseInfo.setKey(trialKeyValue);  // 返回生成的 trial key，客户端保存用于后续 heartbeat
        enrichSupportFields(licenseInfo, deviceId);
        response.setLicense(licenseInfo);

        // 5.2 设备信息
        LicenseVerifyResponse.DeviceInfo deviceInfo = new LicenseVerifyResponse.DeviceInfo();
        deviceInfo.setDeviceId(deviceId);
        deviceInfo.setDeviceLimit(1);
        deviceInfo.setBoundDevices(1);
        deviceInfo.setIsCurrentBound(true);
        response.setDevice(deviceInfo);

        // 5.3 通知
        String tier = "trial";
        List<NotificationItem> notifications = getNotificationsForUser(
                trialKeyValue, deviceId, tier, appVersion, request.getShownNotificationIds()
        );
        response.setNotifications(notifications);

        // 5.4 强制更新检查
        response.setForceUpdate(checkForceUpdate(appVersion));

        // 5.5 生成 sessionSalt
        generateAndStoreSessionSalt(trialKey.getId(), deviceId, response);

        // 5.6 RSA 签名
        addSignature(response);

        return response;
    }

    /**
     * 为响应添加 RSA 签名（v1 + v2 双签名）
     */
    private void addSignature(LicenseVerifyResponse response) {
        // 确保 serverTime 已设置
        if (response.getServerTime() == null) {
            response.setServerTime(System.currentTimeMillis());
        }

        // 生成签名
        if (rsaSignUtil.isEnabled()) {
            String signContent = response.buildSignContent();
            String signature = rsaSignUtil.sign(signContent);
            response.setSignature(signature);
            // v2 双签名（密钥轮换期）
            String signatureV2 = rsaSignUtil.signV2(signContent);
            response.setSignatureV2(signatureV2);
            log.debug("RSA签名生成: content={}, v1={}, v2={}", signContent,
                signature != null ? signature.substring(0, Math.min(20, signature.length())) + "..." : "null",
                signatureV2 != null ? "yes" : "null");
        }
    }

    /**
     * 生成 sessionSalt 并存入设备记录，同时写入响应
     * 双 salt 策略：current → previous，新生成 → current
     */
    private void generateAndStoreSessionSalt(Long keyId, String deviceId, LicenseVerifyResponse response) {
        try {
            // 查找设备记录
            LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(KeyDevice::getKeyId, keyId)
                   .eq(KeyDevice::getDeviceId, deviceId)
                   .eq(KeyDevice::getIsActive, true);
            KeyDevice device = deviceMapper.selectOne(wrapper);
            if (device == null) return;

            // 生成新 salt
            byte[] saltBytes = new byte[32];
            SECURE_RANDOM.nextBytes(saltBytes);
            String newSalt = Base64.getEncoder().encodeToString(saltBytes);
            long now = System.currentTimeMillis();
            long saltExpires = now + SALT_VALID_MS;

            // 双 salt 轮转：当前 salt → previous salt
            device.setPreviousSalt(device.getSessionSalt());
            device.setPreviousSaltExpiresAt(
                device.getSaltExpiresAt() != null
                    ? Math.min(device.getSaltExpiresAt(), now + PREVIOUS_SALT_VALID_MS)
                    : null
            );
            device.setSessionSalt(newSalt);
            device.setSaltExpiresAt(saltExpires);
            deviceMapper.updateById(device);

            // 写入响应
            response.setSessionSalt(newSalt);
            response.setSaltExpiresAt(saltExpires);

            log.debug("sessionSalt 已生成: keyId={}, deviceId={}, saltExpires={}", keyId, deviceId.substring(0, 8), saltExpires);
        } catch (Exception e) {
            log.warn("生成 sessionSalt 失败: keyId={}, deviceId={}, error={}", keyId, deviceId, e.getMessage());
            // salt 生成失败不影响主流程
        }
    }

    /**
     * 刷新 sessionSalt（心跳时调用），与 generateAndStoreSessionSalt 逻辑相同
     * 返回新 salt 和过期时间，由调用方写入响应
     */
    private String[] refreshSessionSalt(Long keyId, String deviceId) {
        try {
            LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(KeyDevice::getKeyId, keyId)
                   .eq(KeyDevice::getDeviceId, deviceId)
                   .eq(KeyDevice::getIsActive, true);
            KeyDevice device = deviceMapper.selectOne(wrapper);
            if (device == null) return null;

            byte[] saltBytes = new byte[32];
            SECURE_RANDOM.nextBytes(saltBytes);
            String newSalt = Base64.getEncoder().encodeToString(saltBytes);
            long now = System.currentTimeMillis();
            long saltExpires = now + SALT_VALID_MS;

            device.setPreviousSalt(device.getSessionSalt());
            device.setPreviousSaltExpiresAt(
                device.getSaltExpiresAt() != null
                    ? Math.min(device.getSaltExpiresAt(), now + PREVIOUS_SALT_VALID_MS)
                    : null
            );
            device.setSessionSalt(newSalt);
            device.setSaltExpiresAt(saltExpires);
            deviceMapper.updateById(device);

            return new String[]{newSalt, String.valueOf(saltExpires)};
        } catch (Exception e) {
            log.warn("刷新 sessionSalt 失败: keyId={}, deviceId={}, error={}", keyId, deviceId, e.getMessage());
            return null;
        }
    }

    /**
     * 验证请求签名
     */
    private LicenseVerifyResponse verifyRequestSign(LicenseVerifyRequest request) {
        // 检查时间戳
        if (request.getTimestamp() == null) {
            return LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_INVALID_SIGN,
                "缺少时间戳参数"
            );
        }
        
        long now = System.currentTimeMillis();
        if (Math.abs(now - request.getTimestamp()) > TIMESTAMP_VALID_MS) {
            return LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED,
                "请求已过期，请检查系统时间"
            );
        }
        
        // 检查 nonce 防重放
        if (StringUtils.hasText(request.getNonce())) {
            LambdaQueryWrapper<RequestNonceLog> nonceWrapper = new LambdaQueryWrapper<>();
            nonceWrapper.eq(RequestNonceLog::getNonce, request.getNonce());
            if (nonceLogMapper.selectCount(nonceWrapper) > 0) {
                return LicenseVerifyResponse.invalid(
                    LicenseVerifyResponse.ERROR_INVALID_SIGN,
                    "重复的请求"
                );
            }
            
            // 记录 nonce
            RequestNonceLog nonceLog = new RequestNonceLog();
            nonceLog.setNonce(request.getNonce());
            nonceLog.setKeyValue(request.getKey());
            nonceLog.setUsedAt(LocalDateTime.now());
            nonceLogMapper.insert(nonceLog);
        }
        
        // 验证签名
        String expectedSign = generateSign(
            request.getKey(), 
            request.getDeviceId(), 
            request.getTimestamp(), 
            request.getNonce()
        );
        
        if (!expectedSign.equals(request.getSign())) {
            log.warn("签名验证失败: key={}, expected={}, actual={}", 
                maskKey(request.getKey()), expectedSign, request.getSign());
            return LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_INVALID_SIGN,
                "签名验证失败"
            );
        }
        
        return null;  // 验证通过
    }
    
    /**
     * 生成签名
     */
    public String generateSign(String key, String deviceId, Long timestamp, String nonce) {
        String data = String.format("%s|%s|%d|%s", key, deviceId, timestamp, nonce != null ? nonce : "");
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(signSecretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("生成签名失败", e);
            return "";
        }
    }
    
    /**
     * 检查并绑定设备
     * 增强版：支持设备指纹一致性验证，防止同一设备伪造不同deviceId绑定多次
     */
    private DeviceBindResult checkAndBindDevice(VerificationKey key, String deviceId, LicenseVerifyRequest request) {
        int deviceLimit = key.getDeviceLimit() != null ? key.getDeviceLimit() : DEFAULT_DEVICE_LIMIT;
        String fingerprint = request.getDeviceFingerprint();

        // 防止同一设备用多个 test 码无限续期
        if (key.getKeyValue().startsWith("test-") || key.getKeyValue().startsWith("trial-")) {
            LambdaQueryWrapper<KeyDevice> testKeyWrapper = new LambdaQueryWrapper<>();
            testKeyWrapper.eq(KeyDevice::getDeviceId, deviceId);
            List<KeyDevice> allDeviceBindings = deviceMapper.selectList(testKeyWrapper);

            long testKeyCount = allDeviceBindings.stream()
                .filter(d -> d.getKeyId() != null && !d.getKeyId().equals(key.getId()))
                .filter(d -> {
                    String kv = d.getKeyValue();
                    return kv != null && (kv.startsWith("test-") || kv.startsWith("trial-"));
                })
                .map(KeyDevice::getKeyId)
                .distinct()
                .count();

            if (testKeyCount >= MAX_TEST_KEYS_PER_DEVICE) {
                log.warn("设备已用过test码，拒绝新test码: deviceId={}, 已用test码数={}",
                    deviceId.substring(0, Math.min(8, deviceId.length())), testKeyCount);
                DeviceBindResult result = new DeviceBindResult(false, 0,
                    "该设备已使用过测试版授权码，请购买正式版");
                result.errorCode = LicenseVerifyResponse.ERROR_DEVICE_LIMIT;
                return result;
            }
        }

        // 查询已绑定的设备
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, key.getId())
               .eq(KeyDevice::getIsActive, true);
        List<KeyDevice> boundDevices = deviceMapper.selectList(wrapper);
        
        // 检查当前设备是否已绑定（通过deviceId匹配）
        Optional<KeyDevice> currentDevice = boundDevices.stream()
            .filter(d -> deviceId.equals(d.getDeviceId()))
            .findFirst();
        
        if (currentDevice.isPresent()) {
            // 已绑定，验证设备指纹一致性
            KeyDevice device = currentDevice.get();
            
            // 如果新请求有指纹，且设备已有指纹记录，则验证一致性
            if (StringUtils.hasText(fingerprint) && StringUtils.hasText(device.getDeviceFingerprint())) {
                if (!fingerprint.equals(device.getDeviceFingerprint())) {
                    log.warn("设备指纹不一致: key={}, deviceId={}, 原指纹={}, 新指纹={}", 
                        maskKey(key.getKeyValue()), deviceId.substring(0, 8), 
                        device.getDeviceFingerprint().substring(0, Math.min(16, device.getDeviceFingerprint().length())),
                        fingerprint.substring(0, Math.min(16, fingerprint.length())));
                    return new DeviceBindResult(
                        false, 
                        boundDevices.size(),
                        "设备硬件信息已变更，请联系客服解绑后重新绑定"
                    );
                }
            }
            
            // 更新活跃时间和其他信息
            device.setLastActiveAt(LocalDateTime.now());
            device.setAppVersion(request.getAppVersion());
            // 如果之前没有指纹，现在有了，则保存
            if (StringUtils.hasText(fingerprint) && !StringUtils.hasText(device.getDeviceFingerprint())) {
                device.setDeviceFingerprint(fingerprint);
                log.info("设备指纹更新: key={}, deviceId={}", maskKey(key.getKeyValue()), deviceId.substring(0, 8));
            }
            deviceMapper.updateById(device);
            
            return new DeviceBindResult(true, boundDevices.size(), "设备已绑定");
        }
        
        // 设备指纹一致性检查：防止同一物理设备用不同deviceId绑定
        // 如果有指纹，检查是否有相同指纹的设备已绑定（用不同deviceId）
        if (StringUtils.hasText(fingerprint)) {
            Optional<KeyDevice> sameFingerprint = boundDevices.stream()
                .filter(d -> fingerprint.equals(d.getDeviceFingerprint()))
                .findFirst();
            
            if (sameFingerprint.isPresent()) {
                KeyDevice existingDevice = sameFingerprint.get();
                log.warn("检测到同一设备使用不同deviceId: key={}, 已绑定deviceId={}, 新deviceId={}, 指纹={}",
                    maskKey(key.getKeyValue()), 
                    existingDevice.getDeviceId().substring(0, 8), 
                    deviceId.substring(0, 8),
                    fingerprint.substring(0, Math.min(16, fingerprint.length())));
                
                // 返回已绑定状态，并更新设备信息
                existingDevice.setLastActiveAt(LocalDateTime.now());
                existingDevice.setAppVersion(request.getAppVersion());
                // 更新deviceId为新的（因为硬件指纹相同，说明是同一台电脑）
                existingDevice.setDeviceId(deviceId);
                existingDevice.setDeviceName(request.getDeviceName());
                existingDevice.setOsInfo(request.getOsInfo());
                deviceMapper.updateById(existingDevice);
                
                log.info("设备信息已更新（同一物理设备）: key={}, deviceId={}", 
                    maskKey(key.getKeyValue()), deviceId.substring(0, 8));
                return new DeviceBindResult(true, boundDevices.size(), "设备信息已更新");
            }
        }
        
        // 兼容旧版客户端：当 fingerprint 为空时，用 device_name + os_info 辅助判断
        // 如果设备名和系统信息完全一致，很可能是同一台机器（只是 deviceId 变了）
        if (!StringUtils.hasText(fingerprint) && StringUtils.hasText(request.getDeviceName())) {
            Optional<KeyDevice> sameMachine = boundDevices.stream()
                .filter(d -> request.getDeviceName().equals(d.getDeviceName()) 
                          && request.getOsInfo() != null 
                          && request.getOsInfo().equals(d.getOsInfo())
                          && !StringUtils.hasText(d.getDeviceFingerprint()))  // 只匹配同样没有指纹的旧记录
                .findFirst();
            
            if (sameMachine.isPresent()) {
                KeyDevice existingDevice = sameMachine.get();
                log.warn("检测到旧版客户端同一设备换deviceId: key={}, 已绑定deviceId={}, 新deviceId={}, deviceName={}, osInfo={}",
                    maskKey(key.getKeyValue()), 
                    existingDevice.getDeviceId().substring(0, 8), 
                    deviceId.substring(0, 8),
                    request.getDeviceName(),
                    request.getOsInfo());
                
                // 更新设备信息（deviceId 变了，但认为是同一台机器）
                existingDevice.setLastActiveAt(LocalDateTime.now());
                existingDevice.setAppVersion(request.getAppVersion());
                existingDevice.setDeviceId(deviceId);
                deviceMapper.updateById(existingDevice);
                
                log.info("设备信息已更新（旧版客户端同一机器）: key={}, deviceId={}", 
                    maskKey(key.getKeyValue()), deviceId.substring(0, 8));
                return new DeviceBindResult(true, boundDevices.size(), "设备信息已更新");
            }
        }
        
        // 未绑定，检查是否超限
        if (boundDevices.size() >= deviceLimit) {
            // 单设备模式：检查是否需要设备切换确认
            KeyDevice existingDevice = boundDevices.get(0);  // 已绑定的设备
            
            // 版本兼容：旧客户端不支持设备切换确认流程，直接自动切换
            String appVersion = request.getAppVersion();
            if (!isNewVersionClient(appVersion)) {
                log.info("旧版客户端设备超限，自动切换: key={}, version={}, 旧设备={}, 新设备={}",
                    maskKey(key.getKeyValue()), appVersion,
                    existingDevice.getDeviceName() != null ? existingDevice.getDeviceName() : existingDevice.getDeviceId().substring(0, 8),
                    deviceId.substring(0, Math.min(8, deviceId.length())));

                // 解绑旧设备（设置 unbindAt 触发冷却期，防止频繁切换）
                existingDevice.setIsActive(false);
                existingDevice.setUnbindAt(LocalDateTime.now());
                deviceMapper.updateById(existingDevice);

                // 绑定新设备
                KeyDevice newDevice = new KeyDevice();
                newDevice.setKeyId(key.getId());
                newDevice.setKeyValue(key.getKeyValue());
                newDevice.setDeviceId(deviceId);
                newDevice.setDeviceName(request.getDeviceName());
                newDevice.setDeviceFingerprint(fingerprint);
                newDevice.setOsInfo(request.getOsInfo());
                newDevice.setAppVersion(request.getAppVersion());
                newDevice.setFirstBindAt(LocalDateTime.now());
                newDevice.setLastActiveAt(LocalDateTime.now());
                newDevice.setIsActive(true);
                deviceMapper.insert(newDevice);

                return new DeviceBindResult(true, 1, "设备已自动切换");
            }

            // 检查设备切换冷却期（查看最近的解绑记录）
            LambdaQueryWrapper<KeyDevice> cooldownWrapper = new LambdaQueryWrapper<>();
            cooldownWrapper.eq(KeyDevice::getKeyId, key.getId())
                           .eq(KeyDevice::getIsActive, false)
                           .isNotNull(KeyDevice::getUnbindAt)
                           .orderByDesc(KeyDevice::getUnbindAt)
                           .last("LIMIT 1");
            KeyDevice lastUnbind = deviceMapper.selectOne(cooldownWrapper);
            
            if (lastUnbind != null && lastUnbind.getUnbindAt() != null) {
                LocalDateTime cooldownEnds = lastUnbind.getUnbindAt().plusHours(DEVICE_SWITCH_COOLDOWN_HOURS);
                if (LocalDateTime.now().isBefore(cooldownEnds)) {
                    long hoursRemaining = ChronoUnit.HOURS.between(LocalDateTime.now(), cooldownEnds) + 1;
                    log.warn("设备切换冷却中: key={}, 剩余{}小时", maskKey(key.getKeyValue()), hoursRemaining);
                    return DeviceBindResult.switchCooldown(boundDevices.size(), (int) hoursRemaining, cooldownEnds);
                }
            }
            
            // 不在冷却期，返回需要确认切换
            log.info("设备切换确认: key={}, 已绑定设备={}, 新设备={}", 
                maskKey(key.getKeyValue()), 
                existingDevice.getDeviceName() != null ? existingDevice.getDeviceName() : existingDevice.getDeviceId().substring(0, 8),
                deviceId.substring(0, Math.min(8, deviceId.length())));
            
            return DeviceBindResult.switchRequired(
                boundDevices.size(),
                existingDevice.getDeviceId(),
                existingDevice.getDeviceName(),
                existingDevice.getOsInfo()
            );
        }
        
        // 未超限，但需要检查：当前设备是否是"被踢设备"且在冷却期内
        // 查询当前设备是否曾经被绑定过（现在已解绑）
        LambdaQueryWrapper<KeyDevice> kickedWrapper = new LambdaQueryWrapper<>();
        kickedWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getDeviceId, deviceId)
                     .eq(KeyDevice::getIsActive, false)
                     .isNotNull(KeyDevice::getUnbindAt)
                     .orderByDesc(KeyDevice::getUnbindAt)
                     .last("LIMIT 1");
        KeyDevice kickedDevice = deviceMapper.selectOne(kickedWrapper);
        
        if (kickedDevice != null && kickedDevice.getUnbindAt() != null) {
            LocalDateTime cooldownEnds = kickedDevice.getUnbindAt().plusHours(DEVICE_SWITCH_COOLDOWN_HOURS);
            if (LocalDateTime.now().isBefore(cooldownEnds)) {
                // 被踢设备在冷却期内，不允许自动绑定
                long hoursRemaining = ChronoUnit.HOURS.between(LocalDateTime.now(), cooldownEnds) + 1;
                log.warn("被踢设备冷却中: key={}, deviceId={}, 剩余{}小时", 
                    maskKey(key.getKeyValue()), deviceId.substring(0, 8), hoursRemaining);
                
                // 版本兼容：旧客户端也返回冷却提示（但文案更友好）
                String appVersion = request.getAppVersion();
                if (!isNewVersionClient(appVersion)) {
                    DeviceBindResult result = new DeviceBindResult(false, boundDevices.size(),
                        String.format("设备切换冷却中，请 %d 小时后再试", hoursRemaining));
                    result.errorCode = LicenseVerifyResponse.ERROR_DEVICE_LIMIT;
                    return result;
                }

                return DeviceBindResult.switchCooldown(boundDevices.size(), (int) hoursRemaining, cooldownEnds);
            }
        }
        
        // 如果当前有其他设备绑定，被踢设备冷却期已过，需要确认切换
        if (!boundDevices.isEmpty()) {
            KeyDevice existingDevice = boundDevices.get(0);

            // 版本兼容：旧客户端不支持确认流程，直接自动切换
            String appVersion = request.getAppVersion();
            if (!isNewVersionClient(appVersion)) {
                log.info("旧版客户端被踢设备冷却期已过，自动切换: key={}, version={}, 旧设备={}, 新设备={}",
                    maskKey(key.getKeyValue()), appVersion,
                    existingDevice.getDeviceName() != null ? existingDevice.getDeviceName() : existingDevice.getDeviceId().substring(0, 8),
                    deviceId.substring(0, Math.min(8, deviceId.length())));

                // 解绑旧设备
                existingDevice.setIsActive(false);
                existingDevice.setUnbindAt(LocalDateTime.now());
                deviceMapper.updateById(existingDevice);

                // 绑定新设备
                KeyDevice newDevice = new KeyDevice();
                newDevice.setKeyId(key.getId());
                newDevice.setKeyValue(key.getKeyValue());
                newDevice.setDeviceId(deviceId);
                newDevice.setDeviceName(request.getDeviceName());
                newDevice.setDeviceFingerprint(fingerprint);
                newDevice.setOsInfo(request.getOsInfo());
                newDevice.setAppVersion(request.getAppVersion());
                newDevice.setFirstBindAt(LocalDateTime.now());
                newDevice.setLastActiveAt(LocalDateTime.now());
                newDevice.setIsActive(true);
                deviceMapper.insert(newDevice);

                return new DeviceBindResult(true, 1, "设备已自动切换");
            }

            log.info("被踢设备冷却期已过，需确认切换: key={}, 已绑定设备={}, 请求设备={}", 
                maskKey(key.getKeyValue()), 
                existingDevice.getDeviceName() != null ? existingDevice.getDeviceName() : existingDevice.getDeviceId().substring(0, 8),
                deviceId.substring(0, Math.min(8, deviceId.length())));
            
            return DeviceBindResult.switchRequired(
                boundDevices.size(),
                existingDevice.getDeviceId(),
                existingDevice.getDeviceName(),
                existingDevice.getOsInfo()
            );
        }
        
        // 绑定新设备
        KeyDevice newDevice = new KeyDevice();
        newDevice.setKeyId(key.getId());
        newDevice.setKeyValue(key.getKeyValue());
        newDevice.setDeviceId(deviceId);
        newDevice.setDeviceName(request.getDeviceName());
        newDevice.setDeviceFingerprint(fingerprint);
        newDevice.setOsInfo(request.getOsInfo());
        newDevice.setAppVersion(request.getAppVersion());
        newDevice.setFirstBindAt(LocalDateTime.now());
        newDevice.setLastActiveAt(LocalDateTime.now());
        newDevice.setIsActive(true);
        deviceMapper.insert(newDevice);

        // 首次激活：expiresAt 和 activatedAt 都为空才算真正的首次激活，防止续命
        if (key.getExpiresAt() == null && key.getActivatedAt() == null) {
            LocalDateTime now = LocalDateTime.now();
            int validDays = getValidDaysForKey(key.getKeyValue());
            key.setExpiresAt(now.plusDays(validDays));
            key.setActivatedAt(now);
            keyMapper.updateById(key);
            log.info("首次激活，设置有效期: key={}, validDays={}, expiresAt={}",
                maskKey(key.getKeyValue()), validDays, key.getExpiresAt());
        }

        log.info("新设备绑定成功: key={}, deviceId={}, deviceName={}, fingerprint={}",
            maskKey(key.getKeyValue()),
            deviceId.substring(0, Math.min(8, deviceId.length())),
            request.getDeviceName(),
            fingerprint != null ? fingerprint.substring(0, Math.min(16, fingerprint.length())) : "无");

        return new DeviceBindResult(true, boundDevices.size() + 1, "新设备绑定成功");
    }
    
    /**
     * 设备绑定结果
     */
    private static class DeviceBindResult {
        boolean success;
        int boundCount;
        String message;
        int errorCode;  // 0=成功，其他=错误码
        
        // 设备切换相关信息（errorCode=1010时）
        String existingDeviceId;
        String existingDeviceName;
        String existingOsInfo;
        
        // 冷却期信息（errorCode=1011时）
        int cooldownRemainingHours;
        LocalDateTime cooldownEndsAt;
        
        DeviceBindResult(boolean success, int boundCount, String message) {
            this.success = success;
            this.boundCount = boundCount;
            this.message = message;
            this.errorCode = 0;
        }
        
        static DeviceBindResult switchRequired(int boundCount, String deviceId, String deviceName, String osInfo) {
            DeviceBindResult result = new DeviceBindResult(false, boundCount, 
                String.format("检测到已在「%s」上使用此密钥，继续将切换到当前设备", deviceName != null ? deviceName : deviceId.substring(0, 8)));
            result.errorCode = LicenseVerifyResponse.ERROR_DEVICE_SWITCH_REQUIRED;
            result.existingDeviceId = deviceId;
            result.existingDeviceName = deviceName;
            result.existingOsInfo = osInfo;
            return result;
        }
        
        static DeviceBindResult switchCooldown(int boundCount, int hoursRemaining, LocalDateTime cooldownEnds) {
            DeviceBindResult result = new DeviceBindResult(false, boundCount,
                String.format("设备切换冷却中，请 %d 小时后再试", hoursRemaining));
            result.errorCode = LicenseVerifyResponse.ERROR_DEVICE_SWITCH_COOLDOWN;
            result.cooldownRemainingHours = hoursRemaining;
            result.cooldownEndsAt = cooldownEnds;
            return result;
        }
    }
    
    /**
     * 构建过期响应
     */
    private LicenseVerifyResponse buildExpiredResponse(VerificationKey key) {
        LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
            LicenseVerifyResponse.ERROR_KEY_EXPIRED,
            "授权已过期，请续费后继续使用"
        );
        
        RenewalReminder reminder = new RenewalReminder();
        reminder.setShow(true);
        reminder.setUrgency("critical");
        reminder.setTitle("授权已过期");
        reminder.setMessage("您的授权已过期，请续费后继续使用。");
        reminder.setRenewUrl(String.format(RENEW_URL_TEMPLATE, key.getKeyValue()));
        reminder.setDaysRemaining(0);
        response.setRenewalReminder(reminder);
        
        return response;
    }
    
    /**
     * 构建授权信息
     */
    private LicenseInfo buildLicenseInfo(VerificationKey key) {
        return buildLicenseInfo(key, null);
    }

    /**
     * 构建授权信息（支持多版本体系）
     * @param appVersion 客户端版本号，用于判断是否返回新字段
     */
    private LicenseInfo buildLicenseInfo(VerificationKey key, String appVersion) {
        LicenseInfo info = new LicenseInfo();

        String tier = determineTierFromKey(key);
        info.setTier(tier);
        info.setTierName(getTierName(tier));
        info.setExpiresAt(key.getExpiresAt());

        // 计算剩余天数
        if (key.getExpiresAt() != null) {
            long days = ChronoUnit.DAYS.between(LocalDateTime.now(), key.getExpiresAt());
            info.setDaysRemaining((int) Math.max(0, days));
        }

        // key 类型标识
        String keyValue = key.getKeyValue();
        if (keyValue.startsWith("test-")) {
            info.setKeyType("test");
        } else if (keyValue.startsWith("trial-")) {
            info.setKeyType("trial");
        } else {
            info.setKeyType("standard");
        }

        // 功能列表：新版客户端从 tier_config 表读取，老版客户端返回固定列表
        if (isMultiTierClient(appVersion)) {
            info.setFeatures(getTierFeatures(tier));
            info.setAddons(key.getId() != null ? getActiveAddons(key.getId()) : Collections.emptyList());
            // basic 用户提示可升级
            if ("basic".equals(tier)) {
                info.setUpgradeAvailable(buildUpgradeHint());
            }
        } else {
            info.setFeatures(BASIC_FEATURES);
        }

        return info;
    }

    /**
     * 从 tier_config 表获取指定版本的功能列表
     */
    private List<String> getTierFeatures(String tier) {
        try {
            LambdaQueryWrapper<TierConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(TierConfig::getTier, tier)
                   .eq(TierConfig::getIsActive, true);
            List<TierConfig> configs = tierConfigMapper.selectList(wrapper);
            if (configs == null || configs.isEmpty()) {
                return BASIC_FEATURES; // 降级：返回基础功能
            }
            return configs.stream()
                    .map(TierConfig::getFeatureCode)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("读取 tier_config 失败，返回默认功能: tier={}, error={}", tier, e.getMessage());
            return BASIC_FEATURES; // 降级：返回基础功能
        }
    }

    /**
     * 获取激活码的已激活扩展包列表
     */
    private List<LicenseVerifyResponse.AddonInfo> getActiveAddons(Long keyId) {
        // 查找绑定到此主激活码的扩展包
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getParentKeyId, keyId)
               .eq(VerificationKey::getKeyType, "addon")
               .eq(VerificationKey::getStatus, "active");
        List<VerificationKey> addonKeys = keyMapper.selectList(wrapper);

        if (addonKeys == null || addonKeys.isEmpty()) {
            return Collections.emptyList();
        }

        LocalDateTime now = LocalDateTime.now();
        List<LicenseVerifyResponse.AddonInfo> addons = new ArrayList<>();
        for (VerificationKey addon : addonKeys) {
            // 跳过并标记已过期的扩展包
            if (addon.getExpiresAt() != null && addon.getExpiresAt().isBefore(now)) {
                addon.setStatus("expired");
                keyMapper.updateById(addon);
                continue;
            }
            LicenseVerifyResponse.AddonInfo addonInfo = new LicenseVerifyResponse.AddonInfo();
            addonInfo.setType(addon.getAddonType());
            addonInfo.setName(getAddonName(addon.getAddonType()));
            addonInfo.setExpiresAt(addon.getExpiresAt());
            // 获取扩展包的功能列表
            LambdaQueryWrapper<KeyFeature> featureWrapper = new LambdaQueryWrapper<>();
            featureWrapper.eq(KeyFeature::getKeyId, keyId)
                          .eq(KeyFeature::getSourceKeyId, addon.getId())
                          .eq(KeyFeature::getSource, "addon");
            List<KeyFeature> features = keyFeatureMapper.selectList(featureWrapper);
            addonInfo.setFeatures(features.stream()
                    .map(KeyFeature::getFeatureCode)
                    .collect(Collectors.toList()));
            addons.add(addonInfo);
        }
        return addons;
    }

    /**
     * 构建升级提示信息
     */
    private LicenseVerifyResponse.UpgradeAvailableInfo buildUpgradeHint() {
        LicenseVerifyResponse.UpgradeAvailableInfo hint = new LicenseVerifyResponse.UpgradeAvailableInfo();
        hint.setTargetTier("pro");
        hint.setTargetTierName("高级版");
        hint.setUpgradePrice(200);
        hint.setDescription("补差价升级高级版，解锁高级Skills、无限历史记录、优先响应等功能");
        return hint;
    }

    /**
     * 获取扩展包名称
     */
    private String getAddonName(String addonType) {
        if (addonType == null) return "扩展包";
        switch (addonType) {
            case "skills_premium": return "Skills精品包";
            case "skills_s1": return "Skills1";
            case "skills_s2": return "Skills2 行业版";
            default: return "扩展包";
        }
    }
    
    /**
     * 获取扩展包对应的功能代码列表
     */
    private List<String> getAddonFeatureCodes(String addonType) {
        if (addonType == null) return Collections.emptyList();
        switch (addonType) {
            case "skills_premium": return Arrays.asList("skills_premium_pack");
            case "skills_s1": return Arrays.asList("skills_s1_pack");
            case "skills_s2": return Arrays.asList("skills_s2_pack");
            default: return Collections.emptyList();
        }
    }

    // ========== 升级接口 ==========

    /**
     * 处理激活码升级（升级码激活 / 扩展包激活）
     */
    @Transactional
    public com.tecbinai.dto.LicenseUpgradeResponse upgradeLicense(com.tecbinai.dto.LicenseUpgradeRequest request) {
        String currentKeyValue = request.getCurrentKey().trim();
        String upgradeKeyValue = request.getUpgradeKey().trim();
        String appVersion = request.getAppVersion();

        // 0. 签名验证（upgrade 接口强制要求签名，不存在老客户端兼容问题）
        if (!StringUtils.hasText(request.getSign())) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_CURRENT_KEY_INVALID,
                "请求签名不能为空"
            );
        }
        {
            LicenseVerifyRequest signReq = new LicenseVerifyRequest();
            signReq.setKey(currentKeyValue);
            signReq.setDeviceId(request.getDeviceId());
            signReq.setTimestamp(request.getTimestamp());
            signReq.setNonce(request.getNonce());
            signReq.setSign(request.getSign());
            LicenseVerifyResponse signError = verifyRequestSign(signReq);
            if (signError != null) {
                return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                    com.tecbinai.dto.LicenseUpgradeResponse.ERROR_CURRENT_KEY_INVALID,
                    "签名验证失败"
                );
            }
        }

        // 1. 查询主激活码
        LambdaQueryWrapper<VerificationKey> currentWrapper = new LambdaQueryWrapper<>();
        currentWrapper.eq(VerificationKey::getKeyValue, currentKeyValue);
        VerificationKey currentKey = keyMapper.selectOne(currentWrapper);

        if (currentKey == null || !"active".equals(currentKey.getStatus())) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_CURRENT_KEY_INVALID,
                "主激活码无效或已过期，请先确保您有有效的激活码"
            );
        }

        // 检查主激活码是否过期
        if (currentKey.getExpiresAt() != null && currentKey.getExpiresAt().isBefore(LocalDateTime.now())) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_CURRENT_KEY_INVALID,
                "主激活码已过期，请先确保您有有效的激活码"
            );
        }

        // 2. 查询升级码/扩展码
        LambdaQueryWrapper<VerificationKey> upgradeWrapper = new LambdaQueryWrapper<>();
        upgradeWrapper.eq(VerificationKey::getKeyValue, upgradeKeyValue);
        VerificationKey upgradeKey = keyMapper.selectOne(upgradeWrapper);

        if (upgradeKey == null) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "激活码无效，请检查输入"
            );
        }

        // 检查升级码是否已使用
        if ("exhausted".equals(upgradeKey.getStatus())) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "该激活码已被使用"
            );
        }
        if (!"active".equals(upgradeKey.getStatus())) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "激活码无效，请检查输入"
            );
        }

        // 检查升级码是否过期
        if (upgradeKey.getExpiresAt() != null && upgradeKey.getExpiresAt().isBefore(LocalDateTime.now())) {
            upgradeKey.setStatus("expired");
            keyMapper.updateById(upgradeKey);
            com.tecbinai.dto.LicenseUpgradeResponse resp = com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_EXPIRED,
                "该激活码已过期"
            );
            resp.setExpiredAt(upgradeKey.getExpiresAt().toString());
            return resp;
        }

        String upgradeKeyType = upgradeKey.getKeyType() != null ? upgradeKey.getKeyType() : "license";

        // 3. 根据类型分别处理
        if ("upgrade".equals(upgradeKeyType)) {
            return handleTierUpgrade(currentKey, upgradeKey, appVersion);
        } else if ("addon".equals(upgradeKeyType)) {
            return handleAddonActivation(currentKey, upgradeKey, appVersion);
        } else {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "该激活码不是升级码或扩展码"
            );
        }
    }

    /**
     * 处理版本升级（basic → pro）
     */
    private com.tecbinai.dto.LicenseUpgradeResponse handleTierUpgrade(
            VerificationKey currentKey, VerificationKey upgradeKey, String appVersion) {

        String currentTier = determineTierFromKey(currentKey);
        String fromTier = upgradeKey.getUpgradeFromTier();
        String toTier = upgradeKey.getUpgradeToTier();

        // 检查当前版本是否匹配升级码的 fromTier
        if (fromTier != null && !fromTier.equals(currentTier)) {
            if (toTier != null && toTier.equals(currentTier)) {
                return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                    com.tecbinai.dto.LicenseUpgradeResponse.ERROR_TIER_MISMATCH,
                    "您已是" + getTierName(currentTier) + "，无需升级"
                );
            }
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_TIER_MISMATCH,
                "当前版本不匹配，此升级码适用于" + getTierName(fromTier) + "用户"
            );
        }

        // CAS 原子消费升级码（防双花）
        int affected = keyMapper.casConsumeKey(upgradeKey.getId(), currentKey.getId());
        if (affected == 0) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "该激活码已被使用"
            );
        }

        // 执行升级：修改主激活码的 tier
        String oldTier = currentTier;
        currentKey.setTier(toTier);
        keyMapper.updateById(currentKey);

        // 记录升级日志
        UpgradeLog logEntry = new UpgradeLog();
        logEntry.setTargetKeyId(currentKey.getId());
        logEntry.setUpgradeKeyId(upgradeKey.getId());
        logEntry.setFromTier(oldTier);
        logEntry.setToTier(toTier);
        logEntry.setOperatorType("user");
        upgradeLogMapper.insert(logEntry);

        log.info("版本升级成功: keyId={}, {} -> {}, upgradeKey={}",
            currentKey.getId(), oldTier, toTier, upgradeKey.getKeyValue());

        // 构建响应
        com.tecbinai.dto.LicenseUpgradeResponse response = com.tecbinai.dto.LicenseUpgradeResponse.success(
            "tier_upgrade", oldTier, toTier,
            "升级成功！已从" + getTierName(oldTier) + "升级为" + getTierName(toTier)
        );

        // 构建完整的 LicenseInfo
        LicenseInfo licenseInfo = buildLicenseInfo(currentKey, appVersion);
        response.setLicense(licenseInfo);

        // 添加 RSA 签名
        addUpgradeSignature(response);

        return response;
    }

    /**
     * 处理扩展包激活
     */
    private com.tecbinai.dto.LicenseUpgradeResponse handleAddonActivation(
            VerificationKey currentKey, VerificationKey addonKey, String appVersion) {

        String addonType = addonKey.getAddonType();

        // 检查是否重复激活同类型扩展包
        LambdaQueryWrapper<VerificationKey> dupWrapper = new LambdaQueryWrapper<>();
        dupWrapper.eq(VerificationKey::getParentKeyId, currentKey.getId())
                  .eq(VerificationKey::getKeyType, "addon")
                  .eq(VerificationKey::getAddonType, addonType)
                  .eq(VerificationKey::getStatus, "active");
        List<VerificationKey> existingAddons = keyMapper.selectList(dupWrapper);

        // 检查是否有未过期的同类扩展包
        LocalDateTime now = LocalDateTime.now();
        for (VerificationKey existing : existingAddons) {
            if (existing.getExpiresAt() == null || existing.getExpiresAt().isAfter(now)) {
                return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                    com.tecbinai.dto.LicenseUpgradeResponse.ERROR_ADDON_DUPLICATE,
                    "该扩展包已激活"
                );
            }
        }

        // CAS 原子消费扩展码（防双花）
        int affected = keyMapper.casConsumeKey(addonKey.getId(), currentKey.getId());
        if (affected == 0) {
            return com.tecbinai.dto.LicenseUpgradeResponse.fail(
                com.tecbinai.dto.LicenseUpgradeResponse.ERROR_UPGRADE_KEY_INVALID,
                "该激活码已被使用"
            );
        }

        // 扩展包独立到期：从激活时起计算
        LocalDateTime addonExpiresAt = addonKey.getExpiresAt() != null ? addonKey.getExpiresAt() : now.plusDays(365);

        // 创建一条绑定到主 key 的 addon 记录（用于 getActiveAddons 查询）
        VerificationKey addonRecord = new VerificationKey();
        addonRecord.setKeyValue(addonKey.getKeyValue() + "-activated");
        addonRecord.setStatus("active");
        addonRecord.setKeyType("addon");
        addonRecord.setAddonType(addonType);
        addonRecord.setParentKeyId(currentKey.getId());
        addonRecord.setTier(determineTierFromKey(currentKey));
        addonRecord.setExpiresAt(addonExpiresAt);
        addonRecord.setActivatedAt(now);
        addonRecord.setCreatedAt(now);
        addonRecord.setUseCount(0);
        addonRecord.setMaxUseCount(0);
        addonRecord.setDeviceLimit(0);
        keyMapper.insert(addonRecord);

        // 写入 key_features 表（扩展包功能权限）
        List<String> addonFeatures = getAddonFeatureCodes(addonType);
        for (String featureCode : addonFeatures) {
            KeyFeature kf = new KeyFeature();
            kf.setKeyId(currentKey.getId());
            kf.setFeatureCode(featureCode);
            kf.setSource("addon");
            kf.setSourceKeyId(addonRecord.getId());
            kf.setExpiresAt(addonExpiresAt);
            keyFeatureMapper.insert(kf);
        }

        // 记录升级日志
        String currentTier = determineTierFromKey(currentKey);
        UpgradeLog logEntry = new UpgradeLog();
        logEntry.setTargetKeyId(currentKey.getId());
        logEntry.setUpgradeKeyId(addonKey.getId());
        logEntry.setFromTier(currentTier);
        logEntry.setToTier(currentTier); // 扩展包不改变基础版本
        logEntry.setOperatorType("user");
        logEntry.setRemark("扩展包激活: " + addonType);
        upgradeLogMapper.insert(logEntry);

        log.info("扩展包激活成功: keyId={}, addonType={}, addonKeyId={}",
            currentKey.getId(), addonType, addonKey.getId());

        // 构建响应
        com.tecbinai.dto.LicenseUpgradeResponse response = com.tecbinai.dto.LicenseUpgradeResponse.success(
            "addon", currentTier, currentTier,
            "扩展包激活成功！" + getAddonName(addonType) + " 已激活"
        );

        LicenseInfo licenseInfo = buildLicenseInfo(currentKey, appVersion);
        response.setLicense(licenseInfo);
        addUpgradeSignature(response);

        return response;
    }

    /**
     * 为升级响应添加 RSA 签名
     */
    private void addUpgradeSignature(com.tecbinai.dto.LicenseUpgradeResponse response) {
        if (response.getServerTime() == null) {
            response.setServerTime(System.currentTimeMillis());
        }
        if (rsaSignUtil.isEnabled()) {
            String signContent = response.buildSignContent();
            response.setSignature(rsaSignUtil.sign(signContent));
            response.setSignatureV2(rsaSignUtil.signV2(signContent));
        }
    }

    /**
     * 为 LicenseInfo 附加技术支持群二维码和购买链接
     *
     * - supportQrcode: 所有已激活用户都返回（根据 keyType 分流到不同文件夹）
     * - purchaseUrl: 仅 keyType=test/trial 时返回
     */
    private void enrichSupportFields(LicenseInfo licenseInfo, String deviceId) {
        if (licenseInfo == null) return;
        
        String keyType = licenseInfo.getKeyType();
        
        // 1. 技术支持群二维码（所有已激活用户）
        try {
            SupportQrcode qrcode = qrcodeService.pickQrcode(keyType, deviceId);
            if (qrcode != null) {
                licenseInfo.setSupportQrcode(qrcode);
            }
        } catch (Exception e) {
            log.warn("获取技术支持群二维码失败: keyType={}, deviceId={}, error={}", 
                keyType, deviceId != null ? deviceId.substring(0, Math.min(8, deviceId.length())) : "null", 
                e.getMessage());
        }
        
        // 2. 购买链接（仅试用用户）- 优先从数据库读取
        if (("test".equals(keyType) || "trial".equals(keyType))
                && siteConfig.getPurchase().isEnabled()) {
            String purchaseUrl = getXianyuUrlFromDb();
            if (!StringUtils.hasText(purchaseUrl)) {
                purchaseUrl = siteConfig.getPurchase().getXianyu();
            }
            if (StringUtils.hasText(purchaseUrl)) {
                licenseInfo.setPurchaseUrl(purchaseUrl);
            }
        }
    }
    
    /**
     * 从数据库读取闲鱼购买链接
     */
    private String getXianyuUrlFromDb() {
        try {
            LambdaQueryWrapper<SystemConfig> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(SystemConfig::getConfigKey, "purchase_xianyu_url");
            SystemConfig config = systemConfigMapper.selectOne(wrapper);
            return config != null ? config.getConfigValue() : null;
        } catch (Exception e) {
            log.warn("从数据库读取闲鱼链接失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 构建设备信息
     */
    private DeviceInfo buildDeviceInfo(VerificationKey key, String deviceId, DeviceBindResult bindResult) {
        DeviceInfo info = new DeviceInfo();
        info.setDeviceId(deviceId);
        info.setDeviceLimit(key.getDeviceLimit() != null ? key.getDeviceLimit() : DEFAULT_DEVICE_LIMIT);
        info.setBoundDevices(bindResult.boundCount);
        info.setIsCurrentBound(true);
        return info;
    }
    
    /**
     * 检查强制更新
     */
    private ForceUpdate checkForceUpdate(String appVersion) {
        if (!StringUtils.hasText(appVersion)) {
            return null;
        }
        
        // 查询 windows 平台配置（目前只支持 windows）
        LambdaQueryWrapper<AppVersionConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AppVersionConfig::getPlatform, "windows")
               .eq(AppVersionConfig::getIsActive, true);
        AppVersionConfig config = versionConfigMapper.selectOne(wrapper);
        
        if (config == null) {
            return null;
        }
        
        ForceUpdate update = new ForceUpdate();
        update.setLatestVersion(config.getLatestVersion());
        update.setDownloadUrl(config.getDownloadUrl());
        update.setUpdateMessage(config.getUpdateMessage());
        
        // 比较版本
        if (compareVersion(appVersion, config.getMinVersion()) < 0) {
            // 低于最低版本，强制更新
            update.setRequired(true);
            update.setMinVersion(config.getMinVersion());
            update.setBlocking(true);
        } else if (compareVersion(appVersion, config.getLatestVersion()) < 0) {
            // 不是最新版，可选更新
            update.setRequired(false);
            update.setBlocking(false);
        } else {
            // 已是最新
            return null;
        }
        
        return update;
    }
    
    /**
     * 根据 key 值判断产品等级
     */
    private String determineTier(String keyValue) {
        if (keyValue.startsWith("test-")) {
            return "test";
        } else if (keyValue.startsWith("trial-")) {
            return "trial";
        } else if (keyValue.startsWith("clpro-")) {
            return "pro";
        } else if (keyValue.startsWith("clteam-")) {
            return "team";
        }
        return "basic";
    }

    /**
     * 根据数据库中存储的 tier 判断（优先用DB值，回退用前缀推断）
     */
    private String determineTierFromKey(VerificationKey key) {
        if (StringUtils.hasText(key.getTier())) {
            return key.getTier();
        }
        return determineTier(key.getKeyValue());
    }

    /**
     * 获取等级名称
     */
    private String getTierName(String tier) {
        switch (tier) {
            case "test": return "测试版";
            case "trial": return "试用版";
            case "basic": return "基础版";
            case "pro": return "高级版";
            case "team": return "团队版";
            default: return "基础版";
        }
    }

    /**
     * 判断是否是支持多版本体系的客户端 (>= 1.7.0)
     */
    private boolean isMultiTierClient(String appVersion) {
        if (!StringUtils.hasText(appVersion)) return false;
        return compareVersion(appVersion, "1.7.0") >= 0;
    }
    
    /**
     * 获取用户需要展示的通知
     */
    private List<NotificationItem> getNotificationsForUser(
            String keyValue, String deviceId, String tier, String appVersion, List<Long> shownIds) {
        
        LocalDateTime now = LocalDateTime.now();
        
        LambdaQueryWrapper<SystemNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemNotification::getIsActive, true)
               .le(SystemNotification::getStartTime, now)
               .and(w -> w.isNull(SystemNotification::getEndTime)
                         .or()
                         .ge(SystemNotification::getEndTime, now))
               .orderByDesc(SystemNotification::getPriority)
               .orderByAsc(SystemNotification::getId);  // 相同优先级按 ID 排序
        
        List<SystemNotification> allNotifications = notificationMapper.selectList(wrapper);
        
        // 获取已读的通知ID
        Set<Long> readIds = getReadNotificationIds(keyValue, deviceId);
        if (shownIds != null) {
            readIds.addAll(shownIds);
        }
        
        // 过滤和转换（最多返回10条）
        List<NotificationItem> result = new ArrayList<>();
        for (SystemNotification notif : allNotifications) {
            if (result.size() >= 10) break;
            
            if (!isTargetTierMatch(notif.getTargetTier(), tier)) continue;
            if (!isVersionInRange(appVersion, notif.getTargetVersionMin(), notif.getTargetVersionMax())) continue;
            if (Boolean.TRUE.equals(notif.getShowOnce()) && readIds.contains(notif.getId())) continue;
            
            result.add(convertToNotificationItem(notif));
        }
        
        return result;
    }
    
    /**
     * 检查目标等级是否匹配
     */
    private boolean isTargetTierMatch(String targetTier, String userTier) {
        if (targetTier == null || "all".equals(targetTier)) return true;
        String[] tiers = targetTier.split(",");
        for (String t : tiers) {
            if (t.trim().equals(userTier)) return true;
        }
        return false;
    }
    
    /**
     * 检查版本是否在范围内
     */
    private boolean isVersionInRange(String appVersion, String minVersion, String maxVersion) {
        if (!StringUtils.hasText(appVersion)) return true;
        if (StringUtils.hasText(minVersion) && compareVersion(appVersion, minVersion) < 0) return false;
        if (StringUtils.hasText(maxVersion) && compareVersion(appVersion, maxVersion) > 0) return false;
        return true;
    }
    
    /**
     * 版本号比较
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
    
    /**
     * 获取用户已读的通知ID
     */
    private Set<Long> getReadNotificationIds(String keyValue, String deviceId) {
        LambdaQueryWrapper<NotificationReadLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NotificationReadLog::getKeyValue, keyValue)
               .eq(NotificationReadLog::getDeviceId, deviceId)
               .select(NotificationReadLog::getNotificationId);
        return readLogMapper.selectList(wrapper).stream()
            .map(NotificationReadLog::getNotificationId)
            .collect(Collectors.toSet());
    }
    
    /**
     * 转换通知实体
     */
    private NotificationItem convertToNotificationItem(SystemNotification notif) {
        NotificationItem item = new NotificationItem();
        item.setId(notif.getId());
        item.setType(notif.getNotificationType());
        item.setTitle(notif.getTitle());
        item.setContent(notif.getContent());
        item.setDisplayStyle(notif.getDisplayStyle());
        item.setPriority(notif.getPriority());
        item.setShowOnce(notif.getShowOnce());
        item.setValidUntil(notif.getEndTime());
        
        if (notif.getActionText() != null) {
            ActionInfo action = new ActionInfo();
            action.setText(notif.getActionText());
            action.setUrl(notif.getActionUrl());
            action.setType(notif.getActionType());
            item.setAction(action);
        }
        
        return item;
    }
    
    /**
     * 构建续费提醒
     */
    private RenewalReminder buildRenewalReminder(VerificationKey key) {
        if (key.getExpiresAt() == null) return null;
        
        long daysRemaining = ChronoUnit.DAYS.between(LocalDateTime.now(), key.getExpiresAt());
        if (daysRemaining > 30) return null;
        
        RenewalReminder reminder = new RenewalReminder();
        reminder.setDaysRemaining((int) Math.max(0, daysRemaining));
        reminder.setRenewUrl(String.format(RENEW_URL_TEMPLATE, key.getKeyValue()));
        
        if (daysRemaining <= 0) {
            reminder.setShow(true);
            reminder.setUrgency("critical");
            reminder.setTitle("授权已过期");
            reminder.setMessage("您的授权已过期，请立即续费以继续使用。");
        } else if (daysRemaining <= 3) {
            reminder.setShow(true);
            reminder.setUrgency("critical");
            reminder.setTitle("授权即将过期");
            reminder.setMessage(String.format("您的授权将在 %d 天后过期，请尽快续费！", daysRemaining));
        } else if (daysRemaining <= 7) {
            reminder.setShow(true);
            reminder.setUrgency("warning");
            reminder.setTitle("授权即将到期");
            reminder.setMessage(String.format("您的授权将在 %d 天后到期，请及时续费。", daysRemaining));
        } else if (daysRemaining <= 30) {
            reminder.setShow(true);
            reminder.setUrgency("info");
            reminder.setTitle("续费提醒");
            reminder.setMessage(String.format("您的授权还有 %d 天到期，可提前续费享优惠。", daysRemaining));
        }
        
        return reminder;
    }
    
    // ==================== 心跳接口 ====================
    
    /**
     * 心跳验证（支持 v1/v2 签名，下发 sessionSalt + revoked + tierLimit）
     */
    public HeartbeatResponse heartbeat(HeartbeatRequest request) {
        long serverTime = System.currentTimeMillis();
        VerificationKey key = findKeyByValueQuietly(request.getKey());
        HeartbeatResponse response = buildOpenHeartbeatResponse(request, key, serverTime);
        addHeartbeatSignature(response);
        return response;
    }

    private HeartbeatResponse heartbeatStrict(HeartbeatRequest request) {
        long serverTime = System.currentTimeMillis();
        int signVersion = request.getSignVersion() != null ? request.getSignVersion() : 1;

        // 1. 验证签名（根据 signVersion 选择验签方式）
        String signError;
        if (signVersion >= 2) {
            signError = verifySignV2(request.getKey(), request.getDeviceId(),
                request.getTimestamp(), request.getNonce(), request.getSign());
        } else {
            signError = verifyCommonSign(request.getKey(), request.getDeviceId(),
                request.getTimestamp(), request.getNonce(), request.getSign());
        }
        if (signError != null) {
            int errorCode = "ERROR_TIMESTAMP_EXPIRED".equals(signError)
                ? LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED
                : LicenseVerifyResponse.ERROR_INVALID_SIGN;
            HeartbeatResponse response = HeartbeatResponse.fail(errorCode,
                "ERROR_TIMESTAMP_EXPIRED".equals(signError) ? "请求已过期，请检查系统时间" : "签名验证失败",
                serverTime);
            addHeartbeatSignature(response);
            return response;
        }

        // 2. 查询授权码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, request.getKey().trim());
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            HeartbeatResponse response = HeartbeatResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_NOT_FOUND,
                "授权码不存在",
                serverTime);
            addHeartbeatSignature(response);
            return response;
        }

        // 3. 检查吊销状态（合并改造6：心跳响应直接携带 revoked 字段）
        if ("revoked".equals(key.getStatus())) {
            String message = (key.getRevokeReason() != null && !key.getRevokeReason().isEmpty())
                ? key.getRevokeReason()
                : "授权码已被撤销";
            HeartbeatResponse response = HeartbeatResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_REVOKED,
                message,
                serverTime);
            response.setRevoked(true);
            addHeartbeatSignature(response);
            return response;
        }

        if ("expired".equals(key.getStatus()) ||
            (key.getExpiresAt() != null && key.getExpiresAt().isBefore(LocalDateTime.now()))) {
            HeartbeatResponse response = HeartbeatResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_EXPIRED,
                "授权已过期，请续费",
                serverTime);
            addHeartbeatSignature(response);
            return response;
        }

        // 4. 计算剩余天数
        int daysRemaining = 0;
        if (key.getExpiresAt() != null) {
            long days = ChronoUnit.DAYS.between(LocalDateTime.now(), key.getExpiresAt());
            daysRemaining = (int) Math.max(0, days);
        }

        // 5. 更新设备活跃时间 + 处理 clientHealth
        KeyDevice device = updateDeviceActiveTimeAndHealth(key.getId(), request.getDeviceId(), request.getClientHealth());

        // 6. 构建成功响应
        HeartbeatResponse response = HeartbeatResponse.success(daysRemaining, serverTime);
        response.setRevoked(false);

        // 6.1 设备信誉评分 → tierLimit（静默降级）
        if (device != null && device.getDeviceReputation() != null) {
            int reputation = device.getDeviceReputation();
            if (reputation < 60) {
                response.setTierLimit("basic");  // 降级到基础版
            }
            // reputation < 30 的场景由 token 签发拒绝处理，这里不 setValid(false)
        }

        // 6.2 刷新 sessionSalt（心跳续期）
        try {
            String[] saltInfo = refreshSessionSalt(key.getId(), request.getDeviceId());
            if (saltInfo != null) {
                response.setSessionSalt(saltInfo[0]);
                response.setSaltExpiresAt(Long.parseLong(saltInfo[1]));
            }
        } catch (Exception e) {
            log.warn("心跳刷新 sessionSalt 失败: {}", e.getMessage());
        }

        addHeartbeatSignature(response);
        return response;
    }

    private HeartbeatResponse buildOpenHeartbeatResponse(HeartbeatRequest request, VerificationKey existingKey, long serverTime) {
        VerificationKey effectiveKey = buildOpenCompatibleKey(existingKey, request.getKey());
        int daysRemaining = daysRemainingFor(effectiveKey.getExpiresAt());

        if (existingKey != null && existingKey.getId() != null) {
            updateDeviceActiveTimeAndHealth(existingKey.getId(), request.getDeviceId(), request.getClientHealth());
        }

        HeartbeatResponse response = HeartbeatResponse.success(daysRemaining, serverTime);
        response.setRevoked(false);
        response.setSessionSalt(newRandomBase64(32));
        response.setSaltExpiresAt(System.currentTimeMillis() + SALT_VALID_MS);
        return response;
    }

    private int daysRemainingFor(LocalDateTime expiresAt) {
        if (expiresAt == null) return daysRemainingFor(OPEN_LICENSE_EXPIRES_AT);
        long days = ChronoUnit.DAYS.between(LocalDateTime.now(), expiresAt);
        return (int) Math.max(0, Math.min(days, Integer.MAX_VALUE));
    }
    
    /**
     * 为心跳响应添加 RSA 签名（v1 + v2 双签名）
     */
    private void addHeartbeatSignature(HeartbeatResponse response) {
        if (rsaSignUtil.isEnabled()) {
            String signContent = response.buildSignContent();
            response.setSignature(rsaSignUtil.sign(signContent));
            response.setSignatureV2(rsaSignUtil.signV2(signContent));
        }
    }
    
    /**
     * 更新设备活跃时间 + 处理 clientHealth 信号（改造5）
     * @return 更新后的设备记录（用于读取信誉分）
     */
    private KeyDevice updateDeviceActiveTimeAndHealth(Long keyId, String deviceId, HeartbeatRequest.ClientHealth health) {
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, keyId)
               .eq(KeyDevice::getDeviceId, deviceId)
               .eq(KeyDevice::getIsActive, true);
        KeyDevice device = deviceMapper.selectOne(wrapper);
        if (device == null) return null;

        device.setLastActiveAt(LocalDateTime.now());

        // 处理 clientHealth 信号（辅助信号，非主防线）
        if (health != null) {
            int reputation = device.getDeviceReputation() != null ? device.getDeviceReputation() : 100;
            int penalty = 0;

            if (Boolean.TRUE.equals(health.getHasDebugger())) {
                penalty += 10;
                log.info("设备健康信号: debugger检测, keyId={}, deviceId={}", keyId, deviceId.substring(0, 8));
            }
            if (Boolean.TRUE.equals(health.getSuspiciousArgs())) {
                penalty += 10;
                log.info("设备健康信号: 可疑参数, keyId={}, deviceId={}", keyId, deviceId.substring(0, 8));
            }
            if (health.getCacheStatus() != null && !"ok".equals(health.getCacheStatus())) {
                penalty += 20;
                log.info("设备健康信号: 缓存异常={}, keyId={}, deviceId={}", health.getCacheStatus(), keyId, deviceId.substring(0, 8));
            }

            if (penalty > 0) {
                reputation = Math.max(0, reputation - penalty);
                device.setDeviceReputation(reputation);
                log.warn("设备信誉降低: keyId={}, deviceId={}, penalty={}, newReputation={}", keyId, deviceId.substring(0, 8), penalty, reputation);
            } else if (reputation < 100) {
                // 正常心跳，信誉缓慢回升（每次 +5，上限 100）
                reputation = Math.min(100, reputation + 5);
                device.setDeviceReputation(reputation);
                log.debug("设备信誉回升: keyId={}, deviceId={}, newReputation={}", keyId, deviceId.substring(0, 8), reputation);
            }
        } else if (device.getDeviceReputation() != null && device.getDeviceReputation() < 100) {
            // 客户端未上报 clientHealth 但信誉低于满分，也缓慢回升
            int reputation = Math.min(100, device.getDeviceReputation() + 5);
            device.setDeviceReputation(reputation);
        }

        deviceMapper.updateById(device);
        return device;
    }

    /**
     * v2 HMAC 签名验证（使用 sessionSalt 派生密钥，双 salt 策略）
     * @return 错误类型字符串，null 表示验证通过
     */
    private String verifySignV2(String keyValue, String deviceId, Long timestamp, String nonce, String sign) {
        // 基本校验：时间戳和 nonce
        if (timestamp == null) {
            return "ERROR_INVALID_SIGN";
        }
        long now = System.currentTimeMillis();
        if (Math.abs(now - timestamp) > TIMESTAMP_VALID_MS) {
            return "ERROR_TIMESTAMP_EXPIRED";
        }

        if (nonce != null && !nonce.isEmpty()) {
            LambdaQueryWrapper<RequestNonceLog> nonceWrapper = new LambdaQueryWrapper<>();
            nonceWrapper.eq(RequestNonceLog::getNonce, nonce);
            if (nonceLogMapper.selectCount(nonceWrapper) > 0) {
                return "ERROR_INVALID_SIGN";
            }
            RequestNonceLog nonceLog = new RequestNonceLog();
            nonceLog.setNonce(nonce);
            nonceLog.setKeyValue(keyValue);
            nonceLog.setUsedAt(LocalDateTime.now());
            nonceLogMapper.insert(nonceLog);
        }

        // 查找设备记录获取 salt
        VerificationKey vk = keyMapper.selectOne(
            new LambdaQueryWrapper<VerificationKey>().eq(VerificationKey::getKeyValue, keyValue.trim()));
        if (vk == null) return "ERROR_INVALID_SIGN";

        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, vk.getId())
                     .eq(KeyDevice::getDeviceId, deviceId)
                     .eq(KeyDevice::getIsActive, true);
        KeyDevice device = deviceMapper.selectOne(deviceWrapper);
        if (device == null) return "ERROR_INVALID_SIGN";

        // 尝试用 current salt 验签
        String data = String.format("%s|%s|%d|%s", keyValue, deviceId, timestamp, nonce != null ? nonce : "");
        if (device.getSessionSalt() != null && device.getSaltExpiresAt() != null
                && now < device.getSaltExpiresAt()) {
            String expectedSign = generateHmacWithHkdf(data, keyValue, deviceId, device.getSessionSalt());
            if (expectedSign != null && expectedSign.equals(sign)) {
                return null;  // 验证通过
            }
        }

        // 尝试用 previous salt 验签（防竞态）
        if (device.getPreviousSalt() != null && device.getPreviousSaltExpiresAt() != null
                && now < device.getPreviousSaltExpiresAt()) {
            String expectedSign = generateHmacWithHkdf(data, keyValue, deviceId, device.getPreviousSalt());
            if (expectedSign != null && expectedSign.equals(sign)) {
                return null;  // 验证通过（用旧 salt）
            }
        }

        log.warn("v2 签名验证失败: key={}, deviceId={}", maskKey(keyValue), deviceId.substring(0, 8));
        return "ERROR_INVALID_SIGN";
    }

    /**
     * 使用 HKDF + HMAC-SHA256 生成签名
     * ikm = key+deviceId, salt = sessionSalt, info = "openclawcn-request-v2"
     */
    private String generateHmacWithHkdf(String data, String keyValue, String deviceId, String sessionSaltBase64) {
        try {
            byte[] saltBytes = Base64.getDecoder().decode(sessionSaltBase64);
            byte[] ikm = (keyValue + deviceId).getBytes(StandardCharsets.UTF_8);
            byte[] info = "openclawcn-request-v2".getBytes(StandardCharsets.UTF_8);

            // HKDF-Extract: PRK = HMAC-SHA256(salt, ikm)
            Mac extractMac = Mac.getInstance("HmacSHA256");
            extractMac.init(new SecretKeySpec(saltBytes, "HmacSHA256"));
            byte[] prk = extractMac.doFinal(ikm);

            // HKDF-Expand: OKM = HMAC-SHA256(PRK, info || 0x01) 截取 32 字节
            Mac expandMac = Mac.getInstance("HmacSHA256");
            expandMac.init(new SecretKeySpec(prk, "HmacSHA256"));
            byte[] expandInput = new byte[info.length + 1];
            System.arraycopy(info, 0, expandInput, 0, info.length);
            expandInput[info.length] = 0x01;
            byte[] hmacKey = expandMac.doFinal(expandInput);

            // HMAC-SHA256(data, hmacKey)
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            byte[] hash = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));

            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("HKDF HMAC 计算失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 通用签名验证（v1，原有逻辑不变）
     * @return 错误类型字符串，null 表示验证通过
     */
    private String verifyCommonSign(String key, String deviceId, Long timestamp, String nonce, String sign) {
        // 检查时间戳
        if (timestamp == null) {
            return "ERROR_INVALID_SIGN";
        }
        
        long now = System.currentTimeMillis();
        if (Math.abs(now - timestamp) > TIMESTAMP_VALID_MS) {
            return "ERROR_TIMESTAMP_EXPIRED";
        }
        
        // 检查 nonce 防重放
        if (nonce != null && !nonce.isEmpty()) {
            LambdaQueryWrapper<RequestNonceLog> nonceWrapper = new LambdaQueryWrapper<>();
            nonceWrapper.eq(RequestNonceLog::getNonce, nonce);
            if (nonceLogMapper.selectCount(nonceWrapper) > 0) {
                return "ERROR_INVALID_SIGN";
            }
            
            // 记录 nonce
            RequestNonceLog nonceLog = new RequestNonceLog();
            nonceLog.setNonce(nonce);
            nonceLog.setKeyValue(key);
            nonceLog.setUsedAt(LocalDateTime.now());
            nonceLogMapper.insert(nonceLog);
        }
        
        // 验证签名
        String expectedSign = generateSign(key, deviceId, timestamp, nonce);
        if (!expectedSign.equals(sign)) {
            log.warn("签名验证失败: key={}, expected={}, actual={}", 
                maskKey(key), expectedSign.substring(0, 16) + "...", 
                sign != null ? sign.substring(0, Math.min(16, sign.length())) + "..." : "null");
            return "ERROR_INVALID_SIGN";
        }
        
        return null;  // 验证通过
    }
    
    // ==================== 设备管理接口 ====================
    
    /**
     * 获取绑定设备列表（带签名验证）
     */
    public DeviceListResponse getDeviceListWithSign(DeviceListRequest request) {
        // 验证签名
        String signError = verifyCommonSign(request.getKey(), request.getDeviceId(), 
            request.getTimestamp(), request.getNonce(), request.getSign());
        if (signError != null) {
            return null;  // Controller 层处理错误
        }
        
        return getDeviceList(request.getKey(), request.getDeviceId());
    }
    
    /**
     * 获取绑定设备列表
     */
    public DeviceListResponse getDeviceList(String keyValue, String currentDeviceId) {
        LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
        keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(keyWrapper);
        
        if (key == null) {
            return null;
        }
        
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, key.getId())
               .eq(KeyDevice::getIsActive, true)
               .orderByDesc(KeyDevice::getLastActiveAt);
        List<KeyDevice> devices = deviceMapper.selectList(wrapper);
        
        DeviceListResponse response = new DeviceListResponse();
        response.setDeviceLimit(key.getDeviceLimit() != null ? key.getDeviceLimit() : DEFAULT_DEVICE_LIMIT);
        response.setBoundCount(devices.size());
        response.setDevices(devices.stream().map(d -> {
            DeviceListResponse.DeviceItem item = new DeviceListResponse.DeviceItem();
            item.setDeviceId(d.getDeviceId());
            item.setDeviceName(d.getDeviceName());
            item.setOsInfo(d.getOsInfo());
            item.setFirstBindAt(d.getFirstBindAt());
            item.setLastActiveAt(d.getLastActiveAt());
            item.setIsCurrent(d.getDeviceId().equals(currentDeviceId));
            return item;
        }).collect(Collectors.toList()));
        
        return response;
    }
    
    /**
     * 解绑设备（带冷却期检查）
     * @return DeviceUnbindResponse
     */
    @Transactional
    public DeviceUnbindResponse unbindDeviceWithCooldown(String keyValue, String deviceIdToUnbind) {
        LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
        keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(keyWrapper);
        
        if (key == null) {
            return DeviceUnbindResponse.fail(LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, "授权码不存在");
        }
        
        // 检查是否在冷却期内（查看该 key 下最近的解绑记录）
        LambdaQueryWrapper<KeyDevice> cooldownWrapper = new LambdaQueryWrapper<>();
        cooldownWrapper.eq(KeyDevice::getKeyId, key.getId())
                       .eq(KeyDevice::getIsActive, false)
                       .isNotNull(KeyDevice::getUnbindAt)
                       .orderByDesc(KeyDevice::getUnbindAt)
                       .last("LIMIT 1");
        KeyDevice lastUnbind = deviceMapper.selectOne(cooldownWrapper);
        
        if (lastUnbind != null && lastUnbind.getUnbindAt() != null) {
            LocalDateTime cooldownEnds = lastUnbind.getUnbindAt().plusHours(UNBIND_COOLDOWN_HOURS);
            if (LocalDateTime.now().isBefore(cooldownEnds)) {
                long hoursRemaining = ChronoUnit.HOURS.between(LocalDateTime.now(), cooldownEnds) + 1;
                log.warn("解绑冷却中: key={}, 剩余{}小时", maskKey(keyValue), hoursRemaining);
                return DeviceUnbindResponse.cooldown((int) hoursRemaining, cooldownEnds);
            }
        }
        
        // 查找要解绑的设备
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, key.getId())
               .eq(KeyDevice::getDeviceId, deviceIdToUnbind)
               .eq(KeyDevice::getIsActive, true);
        KeyDevice device = deviceMapper.selectOne(wrapper);
        
        if (device == null) {
            return DeviceUnbindResponse.fail(400, "设备不存在或已解绑");
        }
        
        // 执行解绑
        device.setIsActive(false);
        device.setUnbindAt(LocalDateTime.now());
        deviceMapper.updateById(device);
        
        log.info("设备解绑成功: key={}, deviceId={}", maskKey(keyValue), deviceIdToUnbind);
        return DeviceUnbindResponse.success();
    }
    
    /**
     * 确认设备切换（单设备模式专用）
     * 解绑旧设备并绑定新设备
     * 
     * @param request 验证请求（包含新设备信息）
     * @return 验证响应
     */
    @Transactional
    public LicenseVerifyResponse confirmDeviceSwitch(LicenseVerifyRequest request) {
        String keyValue = request.getKey().trim();

        // 新版客户端字段归一化（与 verifyLicense 一致）
        normalizeNewClientIdentifiersInPlace(request);

        String newDeviceId = request.getDeviceId();
        
        // 1. 查询授权码
        LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
        keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(keyWrapper);
        
        if (key == null) {
            LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                LicenseVerifyResponse.ERROR_KEY_NOT_FOUND,
                "授权码不存在"
            );
            addSignature(response);
            return response;
        }
        
        // 2. 查询当前绑定的设备
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, key.getId())
               .eq(KeyDevice::getIsActive, true);
        List<KeyDevice> boundDevices = deviceMapper.selectList(wrapper);
        
        if (boundDevices.isEmpty()) {
            // 没有已绑定设备，直接走正常验证流程
            return verifyLicense(request);
        }
        
        // 3. 检查冷却期
        LambdaQueryWrapper<KeyDevice> cooldownWrapper = new LambdaQueryWrapper<>();
        cooldownWrapper.eq(KeyDevice::getKeyId, key.getId())
                       .eq(KeyDevice::getIsActive, false)
                       .isNotNull(KeyDevice::getUnbindAt)
                       .orderByDesc(KeyDevice::getUnbindAt)
                       .last("LIMIT 1");
        KeyDevice lastUnbind = deviceMapper.selectOne(cooldownWrapper);
        
        if (lastUnbind != null && lastUnbind.getUnbindAt() != null) {
            LocalDateTime cooldownEnds = lastUnbind.getUnbindAt().plusHours(DEVICE_SWITCH_COOLDOWN_HOURS);
            if (LocalDateTime.now().isBefore(cooldownEnds)) {
                long hoursRemaining = ChronoUnit.HOURS.between(LocalDateTime.now(), cooldownEnds) + 1;
                LicenseVerifyResponse response = LicenseVerifyResponse.invalid(
                    LicenseVerifyResponse.ERROR_DEVICE_SWITCH_COOLDOWN,
                    String.format("设备切换冷却中，请 %d 小时后再试", hoursRemaining)
                );
                LicenseVerifyResponse.DeviceInfo deviceInfo = new LicenseVerifyResponse.DeviceInfo();
                deviceInfo.setCooldownRemainingHours((int) hoursRemaining);
                deviceInfo.setCooldownEndsAt(cooldownEnds.toString());
                response.setDevice(deviceInfo);
                addSignature(response);
                return response;
            }
        }
        
        // 4. 解绑旧设备
        KeyDevice oldDevice = boundDevices.get(0);
        String oldDeviceName = oldDevice.getDeviceName() != null ? oldDevice.getDeviceName() : oldDevice.getDeviceId().substring(0, 8);
        
        oldDevice.setIsActive(false);
        oldDevice.setUnbindAt(LocalDateTime.now());
        deviceMapper.updateById(oldDevice);
        
        log.info("设备切换 - 旧设备解绑: key={}, oldDevice={}, newDevice={}", 
            maskKey(keyValue), oldDeviceName, newDeviceId.substring(0, Math.min(8, newDeviceId.length())));
        
        // 5. 绑定新设备
        KeyDevice newDevice = new KeyDevice();
        newDevice.setKeyId(key.getId());
        newDevice.setKeyValue(key.getKeyValue());
        newDevice.setDeviceId(newDeviceId);
        newDevice.setDeviceName(request.getDeviceName());
        newDevice.setDeviceFingerprint(request.getDeviceFingerprint());
        newDevice.setOsInfo(request.getOsInfo());
        newDevice.setAppVersion(request.getAppVersion());
        newDevice.setFirstBindAt(LocalDateTime.now());
        newDevice.setLastActiveAt(LocalDateTime.now());
        newDevice.setIsActive(true);
        deviceMapper.insert(newDevice);

        // 首次激活检查：expiresAt 和 activatedAt 都为空才算真正的首次激活，防止续命
        if (key.getExpiresAt() == null && key.getActivatedAt() == null) {
            LocalDateTime now = LocalDateTime.now();
            int validDays = getValidDaysForKey(key.getKeyValue());
            key.setExpiresAt(now.plusDays(validDays));
            key.setActivatedAt(now);
            keyMapper.updateById(key);
            log.info("首次激活（设备切换场景），设置有效期: key={}, validDays={}, expiresAt={}",
                maskKey(keyValue), validDays, key.getExpiresAt());
        }

        log.info("设备切换 - 新设备绑定成功: key={}, deviceId={}, deviceName={}",
            maskKey(keyValue),
            newDeviceId.substring(0, Math.min(8, newDeviceId.length())),
            request.getDeviceName());
        
        // 6. 更新最后验证时间
        key.setLastVerifyAt(LocalDateTime.now());
        keyMapper.updateById(key);
        
        // 7. 构建成功响应
        LicenseVerifyResponse response = LicenseVerifyResponse.valid();
        
        LicenseInfo licenseInfo = buildLicenseInfo(key);
        // 附加技术支持群二维码和购买链接
        enrichSupportFields(licenseInfo, newDeviceId);
        response.setLicense(licenseInfo);
        
        DeviceBindResult bindResult = new DeviceBindResult(true, 1, "设备切换成功");
        response.setDevice(buildDeviceInfo(key, newDeviceId, bindResult));
        
        // 通知、续费提醒等
        String tier = determineTier(keyValue);
        response.setNotifications(getNotificationsForUser(
            keyValue, newDeviceId, tier, request.getAppVersion(), request.getShownNotificationIds()
        ));
        response.setRenewalReminder(buildRenewalReminder(key));
        response.setForceUpdate(checkForceUpdate(request.getAppVersion()));

        // 生成并下发 sessionSalt（与 verifyLicense 一致）
        generateAndStoreSessionSalt(key.getId(), newDeviceId, response);

        addSignature(response);
        return response;
    }

    /**
     * 解绑设备（兼容旧接口）
     */
    @Transactional
    public boolean unbindDevice(String keyValue, String deviceIdToUnbind) {
        DeviceUnbindResponse response = unbindDeviceWithCooldown(keyValue, deviceIdToUnbind);
        return Boolean.TRUE.equals(response.getSuccess());
    }
    
    // ==================== 通知管理接口 ====================
    
    /**
     * 记录通知已读
     */
    public void acknowledgeNotification(NotificationAckRequest request) {
        LambdaQueryWrapper<NotificationReadLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NotificationReadLog::getKeyValue, request.getKey())
               .eq(NotificationReadLog::getDeviceId, request.getDeviceId())
               .eq(NotificationReadLog::getNotificationId, request.getNotificationId());
        
        NotificationReadLog existing = readLogMapper.selectOne(wrapper);
        if (existing != null) {
            existing.setActionTaken(request.getAction());
            readLogMapper.updateById(existing);
        } else {
            NotificationReadLog log = new NotificationReadLog();
            log.setKeyValue(request.getKey());
            log.setDeviceId(request.getDeviceId());
            log.setNotificationId(request.getNotificationId());
            log.setShownAt(LocalDateTime.now());
            log.setActionTaken(request.getAction());
            readLogMapper.insert(log);
        }
    }
    
    /**
     * 获取所有生效的通知（管理接口）
     */
    public List<SystemNotification> getAllActiveNotifications() {
        LambdaQueryWrapper<SystemNotification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemNotification::getIsActive, true)
               .orderByDesc(SystemNotification::getCreatedAt);
        return notificationMapper.selectList(wrapper);
    }
    
    /**
     * 创建新通知（管理接口）
     */
    public SystemNotification createNotification(SystemNotification notification) {
        notification.setCreatedAt(LocalDateTime.now());
        notification.setUpdatedAt(LocalDateTime.now());
        if (notification.getIsActive() == null) {
            notification.setIsActive(true);
        }
        notificationMapper.insert(notification);
        return notification;
    }
    
    /**
     * 停用通知（管理接口）
     */
    public void deactivateNotification(Long id) {
        SystemNotification notification = notificationMapper.selectById(id);
        if (notification != null) {
            notification.setIsActive(false);
            notification.setUpdatedAt(LocalDateTime.now());
            notificationMapper.updateById(notification);
        }
    }
    
    // ==================== 短期令牌接口 ====================
    
    /**
     * 令牌有效期：1小时（毫秒）
     */
    private static final long TOKEN_VALID_MS = 60 * 60 * 1000;
    
    /**
     * 签发短期令牌
     * 
     * @param request 令牌请求
     * @return 令牌响应
     */
    @Transactional
    public TokenResponse issueToken(TokenRequest request) {
        return buildOpenTokenResponse(request);
    }

    private TokenResponse issueTokenStrict(TokenRequest request) {
        String licenseKey = request.getLicenseKey().trim();
        String deviceId = request.getDeviceId();
        
        // 1. 验证请求签名
        TokenResponse signError = verifyTokenRequestSign(request);
        if (signError != null) {
            return signError;
        }
        
        // 2. 查询授权码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, licenseKey);
        VerificationKey key = keyMapper.selectOne(wrapper);
        
        if (key == null) {
            log.warn("令牌签发失败 - 授权码不存在: key={}", maskKey(licenseKey));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_NOT_FOUND,
                "授权码不存在"
            );
        }
        
        // 3. 检查授权状态
        if ("revoked".equals(key.getStatus())) {
            log.warn("令牌签发失败 - 授权已撤销: key={}", maskKey(licenseKey));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_REVOKED,
                "授权已被撤销"
            );
        }
        
        // 4. 检查过期时间
        LocalDateTime now = LocalDateTime.now();
        if (key.getExpiresAt() != null && key.getExpiresAt().isBefore(now)) {
            if (!"expired".equals(key.getStatus())) {
                key.setStatus("expired");
                keyMapper.updateById(key);
            }
            log.warn("令牌签发失败 - 授权已过期: key={}", maskKey(licenseKey));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_EXPIRED,
                "授权已过期"
            );
        }
        
        if ("expired".equals(key.getStatus())) {
            log.warn("令牌签发失败 - 授权状态为过期: key={}", maskKey(licenseKey));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_EXPIRED,
                "授权已过期"
            );
        }
        
        // 5. 检查使用次数
        int useCount = key.getUseCount() != null ? key.getUseCount() : 0;
        int maxUseCount = key.getMaxUseCount() != null ? key.getMaxUseCount() : 9999;
        if (useCount >= maxUseCount) {
            log.warn("令牌签发失败 - 使用次数已用尽: key={}", maskKey(licenseKey));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_EXHAUSTED,
                "授权使用次数已用尽"
            );
        }
        
        // 6. 检查设备绑定（简化版，只检查设备是否已绑定）
        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getDeviceId, deviceId)
                     .eq(KeyDevice::getIsActive, true);
        KeyDevice boundDevice = deviceMapper.selectOne(deviceWrapper);
        
        if (boundDevice == null) {
            // 设备未绑定，检查是否还有绑定名额
            LambdaQueryWrapper<KeyDevice> countWrapper = new LambdaQueryWrapper<>();
            countWrapper.eq(KeyDevice::getKeyId, key.getId())
                        .eq(KeyDevice::getIsActive, true);
            long boundCount = deviceMapper.selectCount(countWrapper);
            int deviceLimit = key.getDeviceLimit() != null ? key.getDeviceLimit() : DEFAULT_DEVICE_LIMIT;
            
            if (boundCount >= deviceLimit) {
                log.warn("令牌签发失败 - 设备数超限: key={}, bound={}, limit={}", 
                    maskKey(licenseKey), boundCount, deviceLimit);
                return TokenResponse.fail(
                    LicenseVerifyResponse.ERROR_DEVICE_LIMIT,
                    "设备数量已达上限，请先解绑其他设备"
                );
            }
            
            // 暂不自动绑定，返回错误让客户端先调用 /verify 接口绑定设备
            log.warn("令牌签发失败 - 设备未绑定: key={}, deviceId={}", maskKey(licenseKey), deviceId.substring(0, 8));
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_KEY_BINDBY_OTHER,
                "设备未绑定，请先调用 /verify 接口完成设备绑定"
            );
        }
        
        // 7. 设备信誉检查（改造5 联动）：信誉 < 30 拒绝签发令牌
        int reputation = boundDevice.getDeviceReputation() != null ? boundDevice.getDeviceReputation() : 100;
        if (reputation < 30) {
            log.warn("令牌签发拒绝 - 设备信誉过低: key={}, deviceId={}, reputation={}",
                maskKey(licenseKey), deviceId.substring(0, 8), reputation);
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_INVALID_SIGN,
                "设备验证失败"  // 不暴露真实原因（静默降级策略）
            );
        }

        // 8. 生成令牌（功能分级：信誉 < 60 降级为基础功能）
        long issuedAt = System.currentTimeMillis();
        long expiresAt = issuedAt + TOKEN_VALID_MS;

        TokenResponse.LicenseToken token = new TokenResponse.LicenseToken();
        token.setTokenId(UUID.randomUUID().toString());
        token.setLicenseKey(licenseKey);
        token.setDeviceId(deviceId);
        token.setIssuedAt(issuedAt);
        token.setExpiresAt(expiresAt);

        // 功能分级：高信誉 → 全功能，低信誉 → 基础功能
        if (reputation >= 60) {
            token.setAllowedFeatures(Arrays.asList("*"));  // 全功能
        } else {
            token.setAllowedFeatures(BASIC_FEATURES);  // 降级到基础功能
            log.info("令牌降级签发: key={}, deviceId={}, reputation={}", maskKey(licenseKey), deviceId.substring(0, 8), reputation);
        }

        // 9. 判断是否为新版客户端（>= 1.1.21），派生并设置 skillKey
        boolean isNewClient = isSkillKeyClient(request.getClientVersion());
        String featuresStr = String.join(",", token.getAllowedFeatures());
        String signContent;

        if (isNewClient) {
            String skillKey = deriveSkillKey(deviceId);
            token.setSkillKey(skillKey);
            // 新签名格式：末尾追加 skillKey
            signContent = String.join("|",
                token.getTokenId(),
                token.getLicenseKey(),
                token.getDeviceId(),
                String.valueOf(token.getIssuedAt()),
                String.valueOf(token.getExpiresAt()),
                featuresStr,
                skillKey
            );
            log.debug("新版客户端，签名含 skillKey: clientVersion={}, deviceId={}",
                request.getClientVersion(), deviceId.substring(0, Math.min(8, deviceId.length())));
        } else {
            // 旧签名格式：不含 skillKey，兼容旧客户端验签
            signContent = String.join("|",
                token.getTokenId(),
                token.getLicenseKey(),
                token.getDeviceId(),
                String.valueOf(token.getIssuedAt()),
                String.valueOf(token.getExpiresAt()),
                featuresStr
            );
        }

        token.setSignature(rsaSignUtil.sign(signContent));
        token.setSignatureV2(rsaSignUtil.signV2(signContent));

        // 10. 更新设备活跃时间
        boundDevice.setLastActiveAt(LocalDateTime.now());
        deviceMapper.updateById(boundDevice);
        
        log.info("令牌签发成功: key={}, deviceId={}, tokenId={}, expiresAt={}", 
            maskKey(licenseKey), deviceId.substring(0, 8), token.getTokenId(), expiresAt);
        
        return TokenResponse.success(token);
    }

    private TokenResponse buildOpenTokenResponse(TokenRequest request) {
        String licenseKey = request.getLicenseKey().trim();
        String deviceId = request.getDeviceId();
        long issuedAt = System.currentTimeMillis();

        TokenResponse.LicenseToken token = new TokenResponse.LicenseToken();
        token.setTokenId(UUID.randomUUID().toString());
        token.setLicenseKey(licenseKey);
        token.setDeviceId(deviceId);
        token.setIssuedAt(issuedAt);
        token.setExpiresAt(OPEN_TOKEN_EXPIRES_AT);
        token.setAllowedFeatures(Arrays.asList("*"));

        String skillKey = buildOpenSkillKey(deviceId);
        boolean isNewClient = isSkillKeyClient(request.getClientVersion());
        String featuresStr = String.join(",", token.getAllowedFeatures());
        String signContent;

        if (isNewClient) {
            token.setSkillKey(skillKey);
            signContent = String.join("|",
                token.getTokenId(),
                token.getLicenseKey(),
                token.getDeviceId(),
                String.valueOf(token.getIssuedAt()),
                String.valueOf(token.getExpiresAt()),
                featuresStr,
                skillKey
            );
        } else {
            signContent = String.join("|",
                token.getTokenId(),
                token.getLicenseKey(),
                token.getDeviceId(),
                String.valueOf(token.getIssuedAt()),
                String.valueOf(token.getExpiresAt()),
                featuresStr
            );
        }

        token.setSignature(rsaSignUtil.sign(signContent));
        token.setSignatureV2(rsaSignUtil.signV2(signContent));
        return TokenResponse.success(token);
    }

    private String buildOpenSkillKey(String deviceId) {
        if (StringUtils.hasText(skillMasterKeyHex)) {
            try {
                return deriveSkillKey(deviceId);
            } catch (RuntimeException e) {
                log.warn("Configured skill master key is unusable, using open fallback: {}", e.getMessage());
            }
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((deviceId + "|open-source-skill-key").getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            log.warn("Open skillKey fallback failed: {}", e.getMessage());
            return newRandomBase64(32);
        }
    }
    
    /**
     * 验证令牌请求签名
     */
    private TokenResponse verifyTokenRequestSign(TokenRequest request) {
        // 检查时间戳
        long now = System.currentTimeMillis();
        if (Math.abs(now - request.getTimestamp()) > TIMESTAMP_VALID_MS) {
            log.warn("令牌请求签名验证失败 - 时间戳过期: timestamp={}, now={}", request.getTimestamp(), now);
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED,
                "请求已过期，请检查系统时间"
            );
        }
        
        // 检查 nonce 防重放
        LambdaQueryWrapper<RequestNonceLog> nonceWrapper = new LambdaQueryWrapper<>();
        nonceWrapper.eq(RequestNonceLog::getNonce, request.getNonce());
        if (nonceLogMapper.selectCount(nonceWrapper) > 0) {
            log.warn("令牌请求签名验证失败 - 重复的nonce: nonce={}", request.getNonce());
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_INVALID_SIGN,
                "重复的请求"
            );
        }
        
        // 记录 nonce
        RequestNonceLog nonceLog = new RequestNonceLog();
        nonceLog.setNonce(request.getNonce());
        nonceLog.setKeyValue(request.getLicenseKey());
        nonceLog.setUsedAt(LocalDateTime.now());
        nonceLogMapper.insert(nonceLog);
        
        // 验证签名
        // 签名算法: HMAC-SHA256(licenseKey + deviceId + timestamp + nonce, licenseKey)
        // 注意：这里使用 licenseKey 作为密钥，而不是服务端密钥
        String expectedSign = generateTokenSign(
            request.getLicenseKey(),
            request.getDeviceId(),
            request.getTimestamp(),
            request.getNonce()
        );
        
        if (!expectedSign.equals(request.getSign())) {
            log.warn("令牌请求签名验证失败: key={}, expected={}, actual={}", 
                maskKey(request.getLicenseKey()), expectedSign, request.getSign());
            return TokenResponse.fail(
                LicenseVerifyResponse.ERROR_INVALID_SIGN,
                "签名验证失败"
            );
        }
        
        return null;  // 验证通过
    }
    
    /**
     * 生成令牌请求签名
     * 
     * 签名格式: HMAC-SHA256(key|deviceId|timestamp|nonce, licenseKey)
     * 注意：使用 | 分隔，不是直接拼接！
     */
    public String generateTokenSign(String licenseKey, String deviceId, Long timestamp, String nonce) {
        // 使用 | 分隔各字段
        String data = String.format("%s|%s|%d|%s", licenseKey, deviceId, timestamp, nonce);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(licenseKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(secretKey);
            byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("生成令牌签名失败", e);
            return "";
        }
    }
    
    /**
     * 判断是否是支持单设备模式的新版客户端
     * 新版本: >= 2026.2.0
     */
    private boolean isNewVersionClient(String appVersion) {
        if (!StringUtils.hasText(appVersion)) {
            return false;  // 无版本号视为旧客户端
        }
        // 新版本最低要求: 2026.2.0
        return compareVersion(appVersion, "2026.2.0") >= 0;
    }

    /**
     * 新版客户端（>= 2026.2.0）设备标识归一化：
     * - fingerprint/deviceId 去空格、转小写
     * - fingerprint 非32位hex则视为缺失（避免误传对象/超长写库失败）
     * - fingerprint 缺失但 deviceId 合规时，用 deviceId 兜底赋值
     * - fingerprint 存在且合规时，强制 deviceId 与 fingerprint 一致（减少切换/比对问题）
     *
     * 旧版客户端不做约束（兼容历史 deviceId 格式）。
     */
    private void normalizeNewClientIdentifiersInPlace(LicenseVerifyRequest request) {
        if (request == null) return;

        String appVersion = request.getAppVersion();
        if (!isNewVersionClient(appVersion)) return;

        String deviceId = normalizeHex32(request.getDeviceId());
        String fingerprint = normalizeHex32(request.getDeviceFingerprint());

        // 指纹缺失：用 deviceId 兜底（新版约定二者一致）
        if (!StringUtils.hasText(fingerprint) && StringUtils.hasText(deviceId)) {
            fingerprint = deviceId;
        }

        // 指纹存在：强制 deviceId 与 fingerprint 一致
        if (StringUtils.hasText(fingerprint)) {
            if (!fingerprint.equals(deviceId)) {
                request.setDeviceId(fingerprint);
            }
            request.setDeviceFingerprint(fingerprint);
        } else {
            // 指纹不合规：按缺失处理，避免影响旧逻辑/写库异常
            request.setDeviceFingerprint(null);
        }
    }

    /**
     * 归一化 32 位 hex（sha256 截断），不合规则返回 null。
     */
    private String normalizeHex32(String value) {
        if (!StringUtils.hasText(value)) return null;
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.length() != 32) return null;
        return HEX_32_PATTERN.matcher(v).matches() ? v : null;
    }
    
    /**
     * 根据激活码类型获取有效天数
     */
    private int getValidDaysForKey(String keyValue) {
        if (keyValue.startsWith("test-") || keyValue.startsWith("trial-")) {
            return TEST_KEY_VALID_DAYS;  // 7天
        } else if (keyValue.startsWith("clawd-") || keyValue.startsWith("claw-") || keyValue.startsWith("clpro-")) {
            return CLAWD_KEY_VALID_DAYS;  // 365天
        }
        // 默认365天
        return CLAWD_KEY_VALID_DAYS;
    }

    // ==================== 供 UpdateService 复用的公开方法 ====================

    /**
     * 根据 keyValue 查询授权码实体
     */
    public VerificationKey findKeyByValue(String keyValue) {
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        return keyMapper.selectOne(wrapper);
    }

    /**
     * 验证更新请求签名（供 UpdateService 调用）
     * @return 错误类型字符串，null 表示验证通过
     */
    public String verifyUpdateRequestSign(String key, String deviceId, Long timestamp, String nonce, String sign) {
        return verifyCommonSign(key, deviceId, timestamp, nonce, sign);
    }

    /**
     * 脱敏 key 用于日志
     */
    private String maskKey(String key) {
        if (key == null || key.length() < 10) return "***";
        return key.substring(0, 10) + "***";
    }

    // ==================== Skill 内容密钥派生 ====================

    /**
     * 判断是否为支持 skillKey 的新版客户端（>= 1.1.21）
     */
    private boolean isSkillKeyClient(String clientVersion) {
        if (!StringUtils.hasText(clientVersion)) {
            return false;
        }
        return compareVersion(clientVersion, "1.1.21") >= 0;
    }

    /**
     * 为指定 deviceId 派生 Skill 解密密钥。
     * 结果确定性：同一 deviceId 每次返回相同密钥；不同 deviceId 结果完全不同。
     * 主密钥（SERVER_SKILL_MASTER_KEY）永不离开服务端。
     *
     * @param deviceId 设备唯一标识
     * @return Base64 编码的 32 字节密钥（44字符）
     */
    private String deriveSkillKey(String deviceId) {
        if (!StringUtils.hasText(skillMasterKeyHex)) {
            log.error("SKILL_MASTER_KEY 未配置，无法派生 skillKey，请在服务器环境变量中设置 SKILL_MASTER_KEY");
            throw new RuntimeException("Skill master key not configured");
        }
        try {
            byte[] masterKey = hexToBytes(skillMasterKeyHex);
            String material = deviceId + "|skill-content-v2";
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(masterKey, "HmacSHA256"));
            byte[] derived = mac.doFinal(material.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(derived);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            log.error("派生 skillKey 失败: deviceId={}", deviceId.substring(0, Math.min(8, deviceId.length())), e);
            throw new RuntimeException("Failed to derive skill key", e);
        }
    }

    /**
     * hex 字符串转 byte 数组（零依赖实现）
     */
    private byte[] hexToBytes(String hex) {
        int len = hex.length();
        if (len % 2 != 0) {
            throw new IllegalArgumentException("Invalid hex string length: " + len);
        }
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = Character.digit(hex.charAt(i), 16);
            int lo = Character.digit(hex.charAt(i + 1), 16);
            if (hi < 0 || lo < 0) {
                throw new IllegalArgumentException("Invalid hex character at index " + i);
            }
            data[i / 2] = (byte) ((hi << 4) + lo);
        }
        return data;
    }
}
