package com.tecbinai.service;

import com.tecbinai.config.SiteConfig;
import com.tecbinai.dto.*;
import com.tecbinai.entity.*;
import com.tecbinai.mapper.*;
import com.tecbinai.util.RsaSignUtil;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 安全加固专项测试
 *
 * 覆盖范围：
 * 1. HKDF 密钥派生 + v2 签名生成/验证
 * 2. HeartbeatResponse.buildSignContent（含 tierLimit + revoked）
 * 3. LicenseVerifyResponse.buildSignContent
 * 4. 心跳接口 v1/v2 分支逻辑
 * 5. 设备信誉评分（扣分/回升/降级/拒绝）
 * 6. 吊销状态在心跳中的传递
 */
@ExtendWith(MockitoExtension.class)
class SecurityHardeningTest {

    @Mock
    private VerificationKeyMapper keyMapper;
    @Mock
    private SystemNotificationMapper notificationMapper;
    @Mock
    private NotificationReadLogMapper readLogMapper;
    @Mock
    private KeyDeviceMapper deviceMapper;
    @Mock
    private AppVersionConfigMapper versionConfigMapper;
    @Mock
    private RequestNonceLogMapper nonceLogMapper;
    @Mock
    private RsaSignUtil rsaSignUtil;
    @Mock
    private QrcodeService qrcodeService;
    @Mock
    private SiteConfig siteConfig;
    @Mock
    private SystemConfigMapper systemConfigMapper;

    @InjectMocks
    private LicenseService licenseService;

    // ========== 测试用数据 ==========

    private VerificationKey createValidKey() {
        VerificationKey key = new VerificationKey();
        key.setId(1L);
        key.setKeyValue("clawd-test-1234-5678-abcd");
        key.setStatus("active");
        key.setExpiresAt(LocalDateTime.now().plusDays(365));
        key.setDeviceLimit(2);
        key.setMaxUseCount(9999);
        key.setUseCount(0);
        return key;
    }

    private KeyDevice createDevice(int reputation) {
        KeyDevice device = new KeyDevice();
        device.setId(1L);
        device.setKeyId(1L);
        device.setDeviceId("device-001");
        device.setIsActive(true);
        device.setDeviceReputation(reputation);
        device.setLastActiveAt(LocalDateTime.now().minusHours(4));
        return device;
    }

    private HeartbeatRequest createHeartbeatRequest() {
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-" + UUID.randomUUID());
        String sign = licenseService.generateSign(
            request.getKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce());
        request.setSign(sign);
        return request;
    }

    private void setupHeartbeatMocks(VerificationKey key, KeyDevice device) {
        lenient().when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        lenient().when(keyMapper.selectOne(any())).thenReturn(key);
        lenient().when(deviceMapper.selectOne(any())).thenReturn(device);
        lenient().when(rsaSignUtil.isEnabled()).thenReturn(false);
    }

    /**
     * 捕获 deviceMapper.updateById 的第一次调用参数（来自 updateDeviceActiveTimeAndHealth）
     * heartbeat 流程中 deviceMapper.updateById 会被调用多次（信誉更新 + salt 刷新）
     */
    private KeyDevice captureFirstDeviceUpdate() {
        ArgumentCaptor<KeyDevice> captor = ArgumentCaptor.forClass(KeyDevice.class);
        verify(deviceMapper, atLeast(1)).updateById(captor.capture());
        return captor.getAllValues().get(0);
    }

    /**
     * 通过反射调用 private generateHmacWithHkdf
     */
    private String invokeGenerateHmacWithHkdf(String data, String keyValue, String deviceId, String sessionSaltBase64) throws Exception {
        Method method = LicenseService.class.getDeclaredMethod(
            "generateHmacWithHkdf", String.class, String.class, String.class, String.class);
        method.setAccessible(true);
        return (String) method.invoke(licenseService, data, keyValue, deviceId, sessionSaltBase64);
    }

    // ==================== HKDF 签名测试 ====================

    @Test
    @DisplayName("HKDF签名 - 返回64位hex字符串")
    void hkdfSign_ReturnsValidHex() throws Exception {
        String salt = Base64.getEncoder().encodeToString(new byte[32]);
        String result = invokeGenerateHmacWithHkdf(
            "test|data|123|nonce", "clawd-key-1234", "device-001", salt);

        assertNotNull(result);
        assertEquals(64, result.length());
        assertTrue(result.matches("^[0-9a-f]{64}$"));
    }

    @Test
    @DisplayName("HKDF签名 - 相同输入相同输出（确定性）")
    void hkdfSign_Deterministic() throws Exception {
        String salt = Base64.getEncoder().encodeToString("fixed-salt-for-test-32-bytes!!".getBytes(StandardCharsets.UTF_8));
        String data = "key1|device1|1706956800000|nonce1";

        String sign1 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt);
        String sign2 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt);

        assertEquals(sign1, sign2);
    }

    @Test
    @DisplayName("HKDF签名 - 不同salt产生不同签名")
    void hkdfSign_DifferentSalt_DifferentResult() throws Exception {
        byte[] salt1Bytes = new byte[32];
        salt1Bytes[0] = 1;
        byte[] salt2Bytes = new byte[32];
        salt2Bytes[0] = 2;
        String salt1 = Base64.getEncoder().encodeToString(salt1Bytes);
        String salt2 = Base64.getEncoder().encodeToString(salt2Bytes);
        String data = "key1|device1|1706956800000|nonce1";

        String sign1 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt1);
        String sign2 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt2);

        assertNotEquals(sign1, sign2);
    }

    @Test
    @DisplayName("HKDF签名 - 不同key产生不同签名")
    void hkdfSign_DifferentKey_DifferentResult() throws Exception {
        String salt = Base64.getEncoder().encodeToString(new byte[32]);
        String data = "key1|device1|1706956800000|nonce1";

        String sign1 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt);
        String sign2 = invokeGenerateHmacWithHkdf(data, "key2", "device1", salt);

        assertNotEquals(sign1, sign2);
    }

    @Test
    @DisplayName("HKDF签名 - 不同deviceId产生不同签名")
    void hkdfSign_DifferentDevice_DifferentResult() throws Exception {
        String salt = Base64.getEncoder().encodeToString(new byte[32]);
        String data = "key1|device1|1706956800000|nonce1";

        String sign1 = invokeGenerateHmacWithHkdf(data, "key1", "device1", salt);
        String sign2 = invokeGenerateHmacWithHkdf(data, "key1", "device2", salt);

        assertNotEquals(sign1, sign2);
    }

    @Test
    @DisplayName("HKDF签名 - 非法Base64 salt返回null")
    void hkdfSign_InvalidBase64Salt_ReturnsNull() throws Exception {
        String result = invokeGenerateHmacWithHkdf(
            "data", "key", "device", "!!!not-valid-base64!!!");

        assertNull(result);
    }

    @Test
    @DisplayName("HKDF签名 - 与v1签名不同")
    void hkdfSign_DiffersFromV1Sign() throws Exception {
        String key = "clawd-test-1234-5678";
        String deviceId = "device-001";
        long timestamp = 1706956800000L;
        String nonce = "abc12345";
        String data = String.format("%s|%s|%d|%s", key, deviceId, timestamp, nonce);
        String salt = Base64.getEncoder().encodeToString(new byte[32]);

        String v1Sign = licenseService.generateSign(key, deviceId, timestamp, nonce);
        String v2Sign = invokeGenerateHmacWithHkdf(data, key, deviceId, salt);

        assertNotEquals(v1Sign, v2Sign, "v2 HKDF 签名应与 v1 静态密钥签名不同");
    }

    // ==================== HeartbeatResponse 签名内容测试 ====================

    @Test
    @DisplayName("心跳签名内容 - 成功响应包含tierLimit和revoked")
    void heartbeatSignContent_Success_IncludesNewFields() {
        HeartbeatResponse response = HeartbeatResponse.success(365, 1706956800000L);
        response.setTierLimit(null);
        response.setRevoked(false);

        String signContent = response.buildSignContent();

        assertEquals("true|365|1706956800000||false", signContent);
    }

    @Test
    @DisplayName("心跳签名内容 - 带tierLimit=basic")
    void heartbeatSignContent_WithTierLimit() {
        HeartbeatResponse response = HeartbeatResponse.success(30, 1706956800000L);
        response.setTierLimit("basic");
        response.setRevoked(false);

        String signContent = response.buildSignContent();

        assertEquals("true|30|1706956800000|basic|false", signContent);
    }

    @Test
    @DisplayName("心跳签名内容 - revoked=true在签名中")
    void heartbeatSignContent_RevokedTrue() {
        HeartbeatResponse response = HeartbeatResponse.fail(1003, "已撤销", 1706956800000L);
        response.setRevoked(true);

        String signContent = response.buildSignContent();

        assertEquals("false|0|1706956800000||true", signContent);
    }

    @Test
    @DisplayName("心跳签名内容 - null字段使用默认值")
    void heartbeatSignContent_NullFields_UseDefaults() {
        HeartbeatResponse response = HeartbeatResponse.success(100, 1706956800000L);

        String signContent = response.buildSignContent();

        assertEquals("true|100|1706956800000||false", signContent);
    }

    @Test
    @DisplayName("心跳签名内容 - 固定5段格式")
    void heartbeatSignContent_Always5Segments() {
        HeartbeatResponse response = HeartbeatResponse.success(10, 1000L);
        String signContent = response.buildSignContent();

        String[] segments = signContent.split("\\|", -1);
        assertEquals(5, segments.length, "签名内容应为5段：valid|daysRemaining|serverTime|tierLimit|revoked");
    }

    // ==================== LicenseVerifyResponse 签名内容测试 ====================

    @Test
    @DisplayName("验证签名内容 - 成功响应包含tier和expiresAt")
    void verifySignContent_Success() {
        LicenseVerifyResponse response = LicenseVerifyResponse.valid();
        LicenseVerifyResponse.LicenseInfo info = new LicenseVerifyResponse.LicenseInfo();
        info.setTier("basic");
        info.setExpiresAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        response.setLicense(info);
        response.setServerTime(1706956800000L);

        String signContent = response.buildSignContent();

        assertTrue(signContent.startsWith("true|basic|"));
        assertTrue(signContent.contains("2026"));
        assertTrue(signContent.endsWith("|1706956800000"));
    }

    @Test
    @DisplayName("验证签名内容 - 失败响应tier和expiresAt为空")
    void verifySignContent_Fail() {
        LicenseVerifyResponse response = LicenseVerifyResponse.invalid(1001, "不存在");

        String signContent = response.buildSignContent();

        assertTrue(signContent.startsWith("false||"));
        String[] segments = signContent.split("\\|", -1);
        assertEquals(4, segments.length);
    }

    @Test
    @DisplayName("验证签名内容 - 固定4段格式")
    void verifySignContent_Always4Segments() {
        LicenseVerifyResponse response = LicenseVerifyResponse.valid();
        String signContent = response.buildSignContent();

        String[] segments = signContent.split("\\|", -1);
        assertEquals(4, segments.length);
    }

    // ==================== 心跳 v1/v2 分支测试 ====================

    @Test
    @DisplayName("心跳v1 - 不传signVersion默认走v1")
    void heartbeat_V1Default() {
        HeartbeatRequest request = createHeartbeatRequest();
        setupHeartbeatMocks(createValidKey(), null);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
    }

    @Test
    @DisplayName("心跳v1 - signVersion=1显式指定")
    void heartbeat_V1Explicit() {
        HeartbeatRequest request = createHeartbeatRequest();
        request.setSignVersion(1);
        setupHeartbeatMocks(createValidKey(), null);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
    }

    @Test
    @DisplayName("心跳v2 - 无salt时签名失败")
    void heartbeat_V2_NoSalt_Fail() {
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-" + UUID.randomUUID());
        request.setSignVersion(2);
        request.setSign("some-v2-sign");

        KeyDevice device = new KeyDevice();
        device.setDeviceId("device-001");
        device.setIsActive(true);
        device.setSessionSalt(null);
        device.setPreviousSalt(null);

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_INVALID_SIGN, response.getErrorCode());
    }

    @Test
    @DisplayName("心跳成功 - revoked=false在响应中")
    void heartbeat_Success_RevokedFalse() {
        HeartbeatRequest request = createHeartbeatRequest();
        setupHeartbeatMocks(createValidKey(), null);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
        assertEquals(false, response.getRevoked());
    }

    @Test
    @DisplayName("心跳 - 吊销状态revoked=true")
    void heartbeat_Revoked() {
        VerificationKey revokedKey = new VerificationKey();
        revokedKey.setId(3L);
        revokedKey.setKeyValue("clawd-test-1234-5678-abcd");
        revokedKey.setStatus("revoked");
        revokedKey.setRevokeReason("违规使用");

        HeartbeatRequest request = createHeartbeatRequest();

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(revokedKey);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_KEY_REVOKED, response.getErrorCode());
        assertTrue(response.getRevoked());
        assertEquals("违规使用", response.getErrorMessage());
    }

    @Test
    @DisplayName("心跳 - 时间戳过期返回正确错误码")
    void heartbeat_ExpiredTimestamp() {
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis() - 2 * 60 * 60 * 1000);
        request.setNonce("test-nonce-expired1");
        request.setSign("any");

        when(rsaSignUtil.isEnabled()).thenReturn(false);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED, response.getErrorCode());
    }

    @Test
    @DisplayName("心跳 - 过期key返回过期错误")
    void heartbeat_ExpiredKey() {
        VerificationKey expiredKey = new VerificationKey();
        expiredKey.setId(2L);
        expiredKey.setKeyValue("clawd-test-1234-5678-abcd");
        expiredKey.setStatus("expired");
        expiredKey.setExpiresAt(LocalDateTime.now().minusDays(30));

        HeartbeatRequest request = createHeartbeatRequest();

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(expiredKey);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_KEY_EXPIRED, response.getErrorCode());
    }

    // ==================== 设备信誉评分测试 ====================

    @Test
    @DisplayName("信誉 - 无clientHealth不扣分")
    void reputation_NoHealth_NoChange() {
        HeartbeatRequest request = createHeartbeatRequest();
        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
        assertNull(response.getTierLimit());
    }

    @Test
    @DisplayName("信誉 - debugger检测扣10分（100→90）")
    void reputation_Debugger_Penalty10() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setHasDebugger(true);
        request.setClientHealth(health);

        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        // updateDeviceActiveTimeAndHealth 将 reputation 设为 90
        // 验证 device 对象的最终状态（对象是引用传递）
        assertEquals(90, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉 - 可疑参数扣10分（100→90）")
    void reputation_SuspiciousArgs_Penalty10() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setSuspiciousArgs(true);
        request.setClientHealth(health);

        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(90, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉 - 缓存异常扣20分（100→80）")
    void reputation_CacheFail_Penalty20() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setCacheStatus("hmac_fail");
        request.setClientHealth(health);

        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(80, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉 - 三重异常扣40分（100→60）")
    void reputation_AllAnomalies_Penalty40() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setHasDebugger(true);
        health.setSuspiciousArgs(true);
        health.setCacheStatus("rsa_fail");
        request.setClientHealth(health);

        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(60, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉 - 低于60时tierLimit=basic")
    void reputation_Below60_TierLimitBasic() {
        HeartbeatRequest request = createHeartbeatRequest();
        KeyDevice device = createDevice(50);
        setupHeartbeatMocks(createValidKey(), device);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
        assertEquals("basic", response.getTierLimit());
    }

    @Test
    @DisplayName("信誉 - 等于60不降级")
    void reputation_Exactly60_NotDegraded() {
        HeartbeatRequest request = createHeartbeatRequest();
        KeyDevice device = createDevice(60);
        setupHeartbeatMocks(createValidKey(), device);

        HeartbeatResponse response = licenseService.heartbeat(request);

        assertTrue(response.getValid());
        assertNull(response.getTierLimit());
    }

    @Test
    @DisplayName("信誉 - 不会低于0（5 - 40 → 0）")
    void reputation_FloorAt0() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setHasDebugger(true);
        health.setSuspiciousArgs(true);
        health.setCacheStatus("missing");
        request.setClientHealth(health);

        KeyDevice device = createDevice(5);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(0, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉回升 - 正常心跳每次+5（70→75）")
    void reputation_Recovery_Plus5() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setHasDebugger(false);
        health.setSuspiciousArgs(false);
        health.setCacheStatus("ok");
        request.setClientHealth(health);

        KeyDevice device = createDevice(70);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(75, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉回升 - 不超过100（98→100）")
    void reputation_Recovery_CapAt100() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setHasDebugger(false);
        health.setSuspiciousArgs(false);
        health.setCacheStatus("ok");
        request.setClientHealth(health);

        KeyDevice device = createDevice(98);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(100, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉回升 - 无clientHealth时也回升（80→85）")
    void reputation_NoHealth_StillRecovers() {
        HeartbeatRequest request = createHeartbeatRequest();
        // 不设置 clientHealth

        KeyDevice device = createDevice(80);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(85, device.getDeviceReputation());
    }

    @Test
    @DisplayName("信誉 - cacheStatus=ok不扣分满分不回升")
    void reputation_CacheOk_NoPenalty() {
        HeartbeatRequest request = createHeartbeatRequest();
        HeartbeatRequest.ClientHealth health = new HeartbeatRequest.ClientHealth();
        health.setCacheStatus("ok");
        request.setClientHealth(health);

        KeyDevice device = createDevice(100);
        setupHeartbeatMocks(createValidKey(), device);

        licenseService.heartbeat(request);

        assertEquals(100, device.getDeviceReputation());
    }

    // ==================== Token 签发信誉检查测试 ====================

    @Test
    @DisplayName("Token - 信誉<30拒绝签发")
    void token_LowReputation_Refused() {
        TokenRequest request = new TokenRequest();
        request.setLicenseKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("nonce-" + UUID.randomUUID());
        request.setSign(licenseService.generateTokenSign(
            request.getLicenseKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce()));

        KeyDevice device = createDevice(20);

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);

        TokenResponse response = licenseService.issueToken(request);

        assertFalse(response.getSuccess());
        assertEquals(LicenseVerifyResponse.ERROR_INVALID_SIGN, response.getErrorCode());
        assertEquals("设备验证失败", response.getErrorMessage());
    }

    @Test
    @DisplayName("Token - 信誉30-59签发基础功能")
    void token_MediumReputation_BasicFeatures() {
        TokenRequest request = new TokenRequest();
        request.setLicenseKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("nonce-" + UUID.randomUUID());
        request.setSign(licenseService.generateTokenSign(
            request.getLicenseKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce()));

        KeyDevice device = createDevice(50);
        device.setLastActiveAt(LocalDateTime.now());

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);
        lenient().when(rsaSignUtil.isEnabled()).thenReturn(false);
        lenient().when(rsaSignUtil.sign(any())).thenReturn("mock-signature");

        TokenResponse response = licenseService.issueToken(request);

        assertTrue(response.getSuccess());
        assertNotNull(response.getToken());
        assertTrue(response.getToken().getAllowedFeatures().contains("basic_chat"));
        assertFalse(response.getToken().getAllowedFeatures().contains("*"));
    }

    @Test
    @DisplayName("Token - 信誉>=60签发全功能")
    void token_HighReputation_AllFeatures() {
        TokenRequest request = new TokenRequest();
        request.setLicenseKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("nonce-" + UUID.randomUUID());
        request.setSign(licenseService.generateTokenSign(
            request.getLicenseKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce()));

        KeyDevice device = createDevice(80);
        device.setLastActiveAt(LocalDateTime.now());

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);
        lenient().when(rsaSignUtil.isEnabled()).thenReturn(false);
        lenient().when(rsaSignUtil.sign(any())).thenReturn("mock-signature");

        TokenResponse response = licenseService.issueToken(request);

        assertTrue(response.getSuccess());
        assertNotNull(response.getToken());
        assertTrue(response.getToken().getAllowedFeatures().contains("*"));
    }

    @Test
    @DisplayName("Token - 信誉恰好30可签发")
    void token_Reputation30_CanIssue() {
        TokenRequest request = new TokenRequest();
        request.setLicenseKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("nonce-" + UUID.randomUUID());
        request.setSign(licenseService.generateTokenSign(
            request.getLicenseKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce()));

        KeyDevice device = createDevice(30);
        device.setLastActiveAt(LocalDateTime.now());

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);
        lenient().when(rsaSignUtil.isEnabled()).thenReturn(false);
        lenient().when(rsaSignUtil.sign(any())).thenReturn("mock-signature");

        TokenResponse response = licenseService.issueToken(request);

        assertTrue(response.getSuccess(), "信誉恰好30应能签发（< 30 才拒绝）");
    }

    @Test
    @DisplayName("Token - 信誉29拒绝签发")
    void token_Reputation29_Refused() {
        TokenRequest request = new TokenRequest();
        request.setLicenseKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("nonce-" + UUID.randomUUID());
        request.setSign(licenseService.generateTokenSign(
            request.getLicenseKey(), request.getDeviceId(),
            request.getTimestamp(), request.getNonce()));

        KeyDevice device = createDevice(29);

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(createValidKey());
        when(deviceMapper.selectOne(any())).thenReturn(device);

        TokenResponse response = licenseService.issueToken(request);

        assertFalse(response.getSuccess());
    }
}
