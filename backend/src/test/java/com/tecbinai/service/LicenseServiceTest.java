package com.tecbinai.service;

import com.tecbinai.dto.*;
import com.tecbinai.entity.*;
import com.tecbinai.mapper.*;
import com.tecbinai.util.RsaSignUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * LicenseService 单元测试
 */
@ExtendWith(MockitoExtension.class)
class LicenseServiceTest {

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

    @InjectMocks
    private LicenseService licenseService;

    private VerificationKey validKey;
    private VerificationKey expiredKey;
    private VerificationKey revokedKey;

    @BeforeEach
    void setUp() {
        // 有效的授权码
        validKey = new VerificationKey();
        validKey.setId(1L);
        validKey.setKeyValue("clawd-test-1234-5678-abcd");
        validKey.setStatus("active");
        validKey.setExpiresAt(LocalDateTime.now().plusDays(365));
        validKey.setDeviceLimit(2);
        validKey.setTier("basic");

        // 过期的授权码
        expiredKey = new VerificationKey();
        expiredKey.setId(2L);
        expiredKey.setKeyValue("clawd-expired-1234");
        expiredKey.setStatus("expired");
        expiredKey.setExpiresAt(LocalDateTime.now().minusDays(30));
        expiredKey.setDeviceLimit(2);

        // 被撤销的授权码
        revokedKey = new VerificationKey();
        revokedKey.setId(3L);
        revokedKey.setKeyValue("clawd-revoked-1234");
        revokedKey.setStatus("revoked");
        revokedKey.setDeviceLimit(2);
    }

    // ==================== 验证接口测试 ====================

    @Test
    @DisplayName("验证成功 - 有效授权码")
    @org.junit.jupiter.api.Disabled("需要集成测试环境 - MyBatis Plus LambdaQueryWrapper 需要完整 Spring 上下文")
    void verifyLicense_ValidKey_Success() {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(validKey);
        when(deviceMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(notificationMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(readLogMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(versionConfigMapper.selectOne(any())).thenReturn(null);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertTrue(response.getValid());
        assertNull(response.getErrorCode());
        assertNotNull(response.getLicense());
        assertEquals("basic", response.getLicense().getTier());
    }

    @Test
    @DisplayName("验证失败 - 授权码不存在")
    void verifyLicense_KeyNotFound_Fail() {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("invalid-key");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(null);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, response.getErrorCode());
    }

    @Test
    @DisplayName("验证失败 - 授权码已过期")
    void verifyLicense_ExpiredKey_Fail() {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-expired-1234");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(expiredKey);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_KEY_EXPIRED, response.getErrorCode());
    }

    @Test
    @DisplayName("验证失败 - 授权码已撤销")
    void verifyLicense_RevokedKey_Fail() {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-revoked-1234");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(revokedKey);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_KEY_REVOKED, response.getErrorCode());
    }

    @Test
    @DisplayName("验证失败 - 设备数超限")
    void verifyLicense_DeviceLimitExceeded_Fail() {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-003"); // 新设备

        // 已绑定 2 台设备
        List<KeyDevice> boundDevices = new ArrayList<>();
        KeyDevice device1 = new KeyDevice();
        device1.setDeviceId("device-001");
        device1.setIsActive(true);
        KeyDevice device2 = new KeyDevice();
        device2.setDeviceId("device-002");
        device2.setIsActive(true);
        boundDevices.add(device1);
        boundDevices.add(device2);

        when(keyMapper.selectOne(any())).thenReturn(validKey);
        when(deviceMapper.selectList(any())).thenReturn(boundDevices);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_DEVICE_LIMIT, response.getErrorCode());
    }

    // ==================== 签名验证测试 ====================

    @Test
    @DisplayName("签名生成 - 格式正确")
    void generateSign_CorrectFormat() {
        // Given
        String key = "clawd-test-1234";
        String deviceId = "device-001";
        Long timestamp = 1706956800000L;
        String nonce = "abcd1234efgh5678";

        // When
        String sign = licenseService.generateSign(key, deviceId, timestamp, nonce);

        // Then
        assertNotNull(sign);
        assertEquals(64, sign.length()); // SHA256 hex = 64 chars
    }

    @Test
    @DisplayName("签名验证 - 相同输入生成相同签名")
    void generateSign_SameInputSameOutput() {
        // Given
        String key = "clawd-test-1234";
        String deviceId = "device-001";
        Long timestamp = 1706956800000L;
        String nonce = "abcd1234efgh5678";

        // When
        String sign1 = licenseService.generateSign(key, deviceId, timestamp, nonce);
        String sign2 = licenseService.generateSign(key, deviceId, timestamp, nonce);

        // Then
        assertEquals(sign1, sign2);
    }

    @Test
    @DisplayName("签名验证 - 不同输入生成不同签名")
    void generateSign_DifferentInputDifferentOutput() {
        // Given
        String key = "clawd-test-1234";
        String deviceId = "device-001";
        Long timestamp = 1706956800000L;
        String nonce1 = "abcd1234efgh5678";
        String nonce2 = "xxxx1234efgh5678";

        // When
        String sign1 = licenseService.generateSign(key, deviceId, timestamp, nonce1);
        String sign2 = licenseService.generateSign(key, deviceId, timestamp, nonce2);

        // Then
        assertNotEquals(sign1, sign2);
    }

    // ==================== 心跳接口测试 ====================

    @Test
    @DisplayName("心跳成功 - 有效授权码")
    void heartbeat_ValidKey_Success() {
        // Given
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        
        // 计算正确的签名
        String sign = licenseService.generateSign(
            request.getKey(), request.getDeviceId(), 
            request.getTimestamp(), request.getNonce());
        request.setSign(sign);

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);
        when(keyMapper.selectOne(any())).thenReturn(validKey);
        when(deviceMapper.selectOne(any())).thenReturn(null);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        HeartbeatResponse response = licenseService.heartbeat(request);

        // Then
        assertTrue(response.getValid());
        assertNull(response.getErrorCode());
        assertTrue(response.getDaysRemaining() > 0);
    }

    @Test
    @DisplayName("心跳失败 - 签名错误")
    void heartbeat_InvalidSign_Fail() {
        // Given
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        request.setSign("invalid-sign");

        when(nonceLogMapper.selectCount(any())).thenReturn(0L);

        // When
        HeartbeatResponse response = licenseService.heartbeat(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_INVALID_SIGN, response.getErrorCode());
    }

    @Test
    @DisplayName("心跳失败 - 时间戳过期")
    void heartbeat_ExpiredTimestamp_Fail() {
        // Given
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234-5678-abcd");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis() - 24 * 60 * 60 * 1000); // 24小时前
        request.setNonce("test-nonce-12345678");
        request.setSign("any-sign");

        // When
        HeartbeatResponse response = licenseService.heartbeat(request);

        // Then
        assertFalse(response.getValid());
        assertEquals(LicenseVerifyResponse.ERROR_TIMESTAMP_EXPIRED, response.getErrorCode());
    }

    // ==================== 设备管理测试 ====================

    @Test
    @DisplayName("获取设备列表 - 成功")
    void getDeviceList_Success() {
        // Given
        String keyValue = "clawd-test-1234-5678-abcd";
        String currentDeviceId = "device-001";

        List<KeyDevice> devices = new ArrayList<>();
        KeyDevice device = new KeyDevice();
        device.setDeviceId("device-001");
        device.setDeviceName("Test PC");
        device.setOsInfo("Windows 11");
        device.setFirstBindAt(LocalDateTime.now().minusDays(30));
        device.setLastActiveAt(LocalDateTime.now());
        device.setIsActive(true);
        devices.add(device);

        when(keyMapper.selectOne(any())).thenReturn(validKey);
        when(deviceMapper.selectList(any())).thenReturn(devices);

        // When
        DeviceListResponse response = licenseService.getDeviceList(keyValue, currentDeviceId);

        // Then
        assertNotNull(response);
        assertEquals(1, response.getBoundCount());
        assertEquals(2, response.getDeviceLimit());
        assertTrue(response.getDevices().get(0).getIsCurrent());
    }

    @Test
    @DisplayName("获取设备列表 - 授权码不存在")
    void getDeviceList_KeyNotFound() {
        // Given
        String keyValue = "invalid-key";
        String currentDeviceId = "device-001";

        when(keyMapper.selectOne(any())).thenReturn(null);

        // When
        DeviceListResponse response = licenseService.getDeviceList(keyValue, currentDeviceId);

        // Then
        assertNull(response);
    }

    @Test
    @DisplayName("解绑设备 - 成功")
    void unbindDevice_Success() {
        // Given
        String keyValue = "clawd-test-1234-5678-abcd";
        String deviceIdToUnbind = "device-002";

        KeyDevice device = new KeyDevice();
        device.setId(1L);
        device.setDeviceId(deviceIdToUnbind);
        device.setIsActive(true);

        when(keyMapper.selectOne(any())).thenReturn(validKey);
        // 第一次查询冷却期（无解绑记录）
        when(deviceMapper.selectOne(any()))
            .thenReturn(null)  // 冷却期查询
            .thenReturn(device); // 设备查询

        // When
        DeviceUnbindResponse response = licenseService.unbindDeviceWithCooldown(keyValue, deviceIdToUnbind);

        // Then
        assertTrue(response.getSuccess());
    }

    @Test
    @DisplayName("解绑设备 - 冷却期内")
    void unbindDevice_Cooldown() {
        // Given
        String keyValue = "clawd-test-1234-5678-abcd";
        String deviceIdToUnbind = "device-002";

        // 最近解绑的设备
        KeyDevice recentlyUnbound = new KeyDevice();
        recentlyUnbound.setId(1L);
        recentlyUnbound.setUnbindAt(LocalDateTime.now().minusHours(12)); // 12小时前解绑
        recentlyUnbound.setIsActive(false);

        when(keyMapper.selectOne(any())).thenReturn(validKey);
        when(deviceMapper.selectOne(any())).thenReturn(recentlyUnbound);

        // When
        DeviceUnbindResponse response = licenseService.unbindDeviceWithCooldown(keyValue, deviceIdToUnbind);

        // Then
        assertFalse(response.getSuccess());
        assertEquals(LicenseVerifyResponse.ERROR_UNBIND_COOLDOWN, response.getErrorCode());
        assertNotNull(response.getCooldownRemainingHours());
        assertTrue(response.getCooldownRemainingHours() > 0);
    }

    // ==================== 续费提醒测试 ====================

    @Test
    @DisplayName("续费提醒 - 剩余30天内显示")
    @org.junit.jupiter.api.Disabled("需要集成测试环境")
    void renewalReminder_ShowWhenLessThan30Days() {
        // Given
        VerificationKey keyWith20Days = new VerificationKey();
        keyWith20Days.setId(1L);
        keyWith20Days.setKeyValue("clawd-test-1234");
        keyWith20Days.setStatus("active");
        keyWith20Days.setExpiresAt(LocalDateTime.now().plusDays(20));
        keyWith20Days.setDeviceLimit(2);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(keyWith20Days);
        when(deviceMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(notificationMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(readLogMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(versionConfigMapper.selectOne(any())).thenReturn(null);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertTrue(response.getValid());
        assertNotNull(response.getRenewalReminder());
        assertTrue(response.getRenewalReminder().getShow());
        assertEquals("info", response.getRenewalReminder().getUrgency());
    }

    @Test
    @DisplayName("续费提醒 - 剩余7天内紧急")
    @org.junit.jupiter.api.Disabled("需要集成测试环境")
    void renewalReminder_CriticalWhenLessThan7Days() {
        // Given
        VerificationKey keyWith5Days = new VerificationKey();
        keyWith5Days.setId(1L);
        keyWith5Days.setKeyValue("clawd-test-1234");
        keyWith5Days.setStatus("active");
        keyWith5Days.setExpiresAt(LocalDateTime.now().plusDays(5));
        keyWith5Days.setDeviceLimit(2);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");

        when(keyMapper.selectOne(any())).thenReturn(keyWith5Days);
        when(deviceMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(notificationMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(readLogMapper.selectList(any())).thenReturn(new ArrayList<>());
        when(versionConfigMapper.selectOne(any())).thenReturn(null);
        when(rsaSignUtil.isEnabled()).thenReturn(false);

        // When
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // Then
        assertTrue(response.getValid());
        assertNotNull(response.getRenewalReminder());
        assertTrue(response.getRenewalReminder().getShow());
        assertEquals("warning", response.getRenewalReminder().getUrgency());
    }
}
