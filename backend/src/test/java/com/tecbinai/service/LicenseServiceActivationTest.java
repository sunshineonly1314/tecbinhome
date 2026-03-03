package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.dto.LicenseVerifyRequest;
import com.tecbinai.dto.LicenseVerifyResponse;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 测试激活码有效期从首次激活开始计算的逻辑
 */
@SpringBootTest
@Transactional
public class LicenseServiceActivationTest {

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private VerificationKeyMapper keyMapper;

    @Autowired
    private KeyDeviceMapper deviceMapper;

    private String testKeyValue;
    private String testDeviceId;

    @BeforeEach
    public void setUp() {
        // 生成测试数据
        testKeyValue = "test-" + System.currentTimeMillis() + "-junit";
        testDeviceId = "device-" + System.currentTimeMillis();
    }

    /**
     * 测试：test授权码首次激活时，有效期应设置为7天
     */
    @Test
    public void testFirstActivation_TestKey_ShouldSetExpiryTo7Days() {
        // 1. 插入未激活的test授权码（expires_at=NULL）
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);  // 关键：未激活时为NULL
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        // 验证插入时expires_at为NULL
        assertNull(key.getExpiresAt(), "插入时expires_at应为NULL");

        // 2. 首次激活（调用验证接口）
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LocalDateTime activationTime = LocalDateTime.now();
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // 3. 验证响应成功
        assertTrue(response.getValid(), "首次激活应该成功");

        // 4. 查询激活后的状态
        VerificationKey activatedKey = keyMapper.selectById(key.getId());

        // 5. 验证expires_at已被设置
        assertNotNull(activatedKey.getExpiresAt(), "激活后expires_at应该被设置");
        assertNotNull(activatedKey.getActivatedAt(), "激活后activated_at应该被设置");

        // 6. 验证有效期是7天（test授权码）
        LocalDateTime expectedExpiry = activatedKey.getActivatedAt().plusDays(7);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(
            activatedKey.getExpiresAt(), expectedExpiry
        ));

        assertTrue(secondsDiff < 5,
            String.format("有效期应该是从激活时间+7天，误差: %d秒", secondsDiff));

        // 7. 验证API返回的剩余天数
        Integer daysRemaining = response.getLicense().getDaysRemaining();
        assertNotNull(daysRemaining, "API应返回剩余天数");
        assertTrue(daysRemaining >= 6 && daysRemaining <= 7,
            String.format("剩余天数应该接近7天，实际: %d", daysRemaining));
    }

    /**
     * 测试：clawd授权码首次激活时，有效期应设置为365天
     */
    @Test
    public void testFirstActivation_ClawdKey_ShouldSetExpiryTo365Days() {
        // 1. 插入未激活的clawd授权码
        String clawdKey = "clawd-" + System.currentTimeMillis() + "-junit";
        VerificationKey key = new VerificationKey();
        key.setKeyValue(clawdKey);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(9999);
        key.setDeviceLimit(1);
        key.setTier("basic");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        // 2. 首次激活
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(clawdKey);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertTrue(response.getValid(), "首次激活应该成功");

        // 3. 验证有效期是365天
        VerificationKey activatedKey = keyMapper.selectById(key.getId());
        assertNotNull(activatedKey.getExpiresAt());
        assertNotNull(activatedKey.getActivatedAt());

        LocalDateTime expectedExpiry = activatedKey.getActivatedAt().plusDays(365);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(
            activatedKey.getExpiresAt(), expectedExpiry
        ));

        assertTrue(secondsDiff < 5,
            String.format("有效期应该是从激活时间+365天，误差: %d秒", secondsDiff));

        // 4. 验证API返回的剩余天数
        Integer daysRemaining = response.getLicense().getDaysRemaining();
        assertTrue(daysRemaining >= 364 && daysRemaining <= 365,
            String.format("剩余天数应该接近365天，实际: %d", daysRemaining));
    }

    /**
     * 测试：已激活的授权码不应再次修改expires_at
     */
    @Test
    public void testSecondActivation_ShouldNotChangeExpiry() {
        // 1. 插入已激活的授权码
        LocalDateTime activatedAt = LocalDateTime.now().minusDays(3);
        LocalDateTime expiresAt = activatedAt.plusDays(7);

        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(expiresAt);
        key.setActivatedAt(activatedAt);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now().minusDays(3));
        keyMapper.insert(key);

        // 先绑定设备
        KeyDevice device = new KeyDevice();
        device.setKeyId(key.getId());
        device.setKeyValue(testKeyValue);
        device.setDeviceId(testDeviceId);
        device.setDeviceName("Test Device");
        device.setOsInfo("Windows 11");
        device.setAppVersion("2026.2.1");
        device.setFirstBindAt(LocalDateTime.now().minusDays(3));
        device.setLastActiveAt(LocalDateTime.now().minusDays(3));
        device.setIsActive(true);
        deviceMapper.insert(device);

        // 2. 再次验证（非首次）
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertTrue(response.getValid());

        // 3. 验证expires_at没有改变（使用秒级比较，避免 H2 纳秒精度截断导致 assertEquals 失败）
        VerificationKey reactivatedKey = keyMapper.selectById(key.getId());
        long expiryDiff = Math.abs(ChronoUnit.SECONDS.between(expiresAt, reactivatedKey.getExpiresAt()));
        assertTrue(expiryDiff < 2,
            "已激活的授权码，expires_at不应该被修改");
        long activatedDiff = Math.abs(ChronoUnit.SECONDS.between(activatedAt, reactivatedKey.getActivatedAt()));
        assertTrue(activatedDiff < 2,
            "已激活的授权码，activated_at不应该被修改");

        // 4. 验证剩余天数应该是4天左右
        Integer daysRemaining = response.getLicense().getDaysRemaining();
        assertTrue(daysRemaining >= 3 && daysRemaining <= 4,
            String.format("剩余天数应该是4天左右，实际: %d", daysRemaining));
    }

    /**
     * 测试：设备切换场景下的首次激活
     */
    @Test
    public void testDeviceSwitch_FirstActivation_ShouldSetExpiry() {
        // 1. 插入未激活的授权码
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        // 2. 通过设备切换接口激活
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.confirmDeviceSwitch(request);
        assertTrue(response.getValid());

        // 3. 验证有效期已设置
        VerificationKey activatedKey = keyMapper.selectById(key.getId());
        assertNotNull(activatedKey.getExpiresAt());
        assertNotNull(activatedKey.getActivatedAt());

        LocalDateTime expectedExpiry = activatedKey.getActivatedAt().plusDays(7);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(
            activatedKey.getExpiresAt(), expectedExpiry
        ));

        assertTrue(secondsDiff < 5,
            String.format("设备切换场景的首次激活，有效期应该是7天，误差: %d秒", secondsDiff));
    }

    /**
     * 测试：防续命 - expires_at被置NULL但activated_at还在时，不应重新计算有效期
     */
    @Test
    public void testAntiRenewal_ExpiresAtNullButActivatedAtExists_ShouldNotResetExpiry() {
        // 1. 模拟已激活过的授权码，但 expires_at 被人为置为 NULL（续命攻击场景）
        LocalDateTime originalActivatedAt = LocalDateTime.now().minusDays(10);

        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);  // 模拟被手动清空
        key.setActivatedAt(originalActivatedAt);  // 但 activatedAt 还在，说明之前已激活过
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now().minusDays(10));
        keyMapper.insert(key);

        // 2. 用户尝试验证（期望不会重新设置有效期）
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        licenseService.verifyLicense(request);

        // 3. 验证 expires_at 仍然是 NULL（没有被重新设置）
        VerificationKey afterKey = keyMapper.selectById(key.getId());
        assertNull(afterKey.getExpiresAt(),
            "防续命：expires_at被清空但activated_at还在时，不应重新计算有效期");

        // 4. 验证 activated_at 没有被修改
        long activatedDiff = Math.abs(ChronoUnit.SECONDS.between(
            originalActivatedAt, afterKey.getActivatedAt()));
        assertTrue(activatedDiff < 2,
            "activated_at 不应该被修改");
    }

    /**
     * 测试：同一设备用第2个test码应被拒绝（防无限续期）
     */
    @Test
    public void testSameDevice_SecondTestKey_ShouldBeRejected() {
        // 1. 第一个 test 码在设备A上激活成功
        String testKey1 = "test-" + System.currentTimeMillis() + "-first";
        VerificationKey key1 = new VerificationKey();
        key1.setKeyValue(testKey1);
        key1.setStatus("active");
        key1.setExpiresAt(null);
        key1.setActivatedAt(null);
        key1.setUseCount(0);
        key1.setMaxUseCount(999);
        key1.setDeviceLimit(1);
        key1.setTier("test");
        key1.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key1);

        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(testKey1);
        request1.setDeviceId(testDeviceId);
        request1.setDeviceName("Test Device");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        LicenseVerifyResponse response1 = licenseService.verifyLicense(request1);
        assertTrue(response1.getValid(), "第一个test码应激活成功");

        // 2. 第二个 test 码在同一设备上应被拒绝
        String testKey2 = "test-" + (System.currentTimeMillis() + 1) + "-second";
        VerificationKey key2 = new VerificationKey();
        key2.setKeyValue(testKey2);
        key2.setStatus("active");
        key2.setExpiresAt(null);
        key2.setActivatedAt(null);
        key2.setUseCount(0);
        key2.setMaxUseCount(999);
        key2.setDeviceLimit(1);
        key2.setTier("test");
        key2.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key2);

        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(testKey2);
        request2.setDeviceId(testDeviceId);  // 同一设备
        request2.setDeviceName("Test Device");
        request2.setOsInfo("Windows 11");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertFalse(response2.getValid(), "同一设备第二个test码应被拒绝");
    }

    /**
     * 测试：同一设备用 clawd 正式码不受 test 码限制影响
     */
    @Test
    public void testSameDevice_ClawdKeyAfterTestKey_ShouldSucceed() {
        // 1. 先用 test 码激活
        String testKey = "test-" + System.currentTimeMillis() + "-first";
        VerificationKey key1 = new VerificationKey();
        key1.setKeyValue(testKey);
        key1.setStatus("active");
        key1.setExpiresAt(null);
        key1.setActivatedAt(null);
        key1.setUseCount(0);
        key1.setMaxUseCount(999);
        key1.setDeviceLimit(1);
        key1.setTier("test");
        key1.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key1);

        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(testKey);
        request1.setDeviceId(testDeviceId);
        request1.setDeviceName("Test Device");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        licenseService.verifyLicense(request1);

        // 2. 解绑 test 码的设备（模拟过期后用正式码）
        LambdaQueryWrapper<KeyDevice> unbindWrapper = new LambdaQueryWrapper<>();
        unbindWrapper.eq(KeyDevice::getKeyId, key1.getId())
                     .eq(KeyDevice::getIsActive, true);
        KeyDevice device = deviceMapper.selectOne(unbindWrapper);
        if (device != null) {
            device.setIsActive(false);
            device.setUnbindAt(LocalDateTime.now());
            deviceMapper.updateById(device);
        }

        // 3. 同一设备用 clawd 正式码应该成功
        String clawdKey = "clawd-" + System.currentTimeMillis() + "-formal";
        VerificationKey key2 = new VerificationKey();
        key2.setKeyValue(clawdKey);
        key2.setStatus("active");
        key2.setExpiresAt(null);
        key2.setActivatedAt(null);
        key2.setUseCount(0);
        key2.setMaxUseCount(9999);
        key2.setDeviceLimit(1);
        key2.setTier("basic");
        key2.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key2);

        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(clawdKey);
        request2.setDeviceId(testDeviceId);  // 同一设备
        request2.setDeviceName("Test Device");
        request2.setOsInfo("Windows 11");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertTrue(response2.getValid(), "clawd正式码不受test码限制影响，应激活成功");
    }

    // ==================== 顶级测试：边界场景全覆盖 ====================

    /**
     * 测试：已过期的 test 码验证应返回失败
     */
    @Test
    public void testExpiredTestKey_ShouldReturnInvalid() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setActivatedAt(LocalDateTime.now().minusDays(10));
        key.setExpiresAt(LocalDateTime.now().minusDays(3)); // 3天前已过期
        key.setUseCount(1);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now().minusDays(10));
        keyMapper.insert(key);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertFalse(response.getValid(), "已过期的test码应返回无效");

        // 验证 expires_at 没有被重置（不会续命）
        VerificationKey afterKey = keyMapper.selectById(key.getId());
        assertTrue(afterKey.getExpiresAt().isBefore(LocalDateTime.now()),
            "过期码的 expires_at 不应被修改为未来时间");
    }

    /**
     * 测试：claw- 前缀码（老格式）首次激活 → 365 天
     */
    @Test
    public void testFirstActivation_ClawKey_ShouldSetExpiryTo365Days() {
        String clawKey = "claw-" + System.currentTimeMillis() + "-junit";
        VerificationKey key = new VerificationKey();
        key.setKeyValue(clawKey);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(9999);
        key.setDeviceLimit(1);
        key.setTier("basic");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(clawKey);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertTrue(response.getValid(), "claw-前缀码首次激活应成功");

        VerificationKey activatedKey = keyMapper.selectById(key.getId());
        assertNotNull(activatedKey.getExpiresAt());
        LocalDateTime expectedExpiry = activatedKey.getActivatedAt().plusDays(365);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(
            activatedKey.getExpiresAt(), expectedExpiry));
        assertTrue(secondsDiff < 5,
            String.format("claw-前缀码有效期应为365天，误差: %d秒", secondsDiff));
    }

    /**
     * 测试：设备切换场景的防续命（confirmDeviceSwitch 路径）
     * 已激活过的码通过设备切换不应重新计算有效期
     */
    @Test
    public void testDeviceSwitch_AntiRenewal_ShouldNotResetExpiry() {
        // 1. 插入已激活码，设备A已绑定
        LocalDateTime originalActivatedAt = LocalDateTime.now().minusDays(5);
        LocalDateTime originalExpiresAt = originalActivatedAt.plusDays(7); // 还剩2天

        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(originalExpiresAt);
        key.setActivatedAt(originalActivatedAt);
        key.setUseCount(1);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now().minusDays(5));
        keyMapper.insert(key);

        // 绑定设备A
        KeyDevice deviceA = new KeyDevice();
        deviceA.setKeyId(key.getId());
        deviceA.setKeyValue(testKeyValue);
        deviceA.setDeviceId("deviceA-" + System.currentTimeMillis());
        deviceA.setDeviceName("Device A");
        deviceA.setOsInfo("Windows 11");
        deviceA.setAppVersion("2026.2.1");
        deviceA.setFirstBindAt(LocalDateTime.now().minusDays(5));
        deviceA.setLastActiveAt(LocalDateTime.now().minusDays(1));
        deviceA.setIsActive(true);
        deviceMapper.insert(deviceA);

        // 2. 设备B尝试通过设备切换激活
        String deviceBId = "deviceB-" + System.currentTimeMillis();
        LicenseVerifyRequest switchRequest = new LicenseVerifyRequest();
        switchRequest.setKey(testKeyValue);
        switchRequest.setDeviceId(deviceBId);
        switchRequest.setDeviceName("Device B");
        switchRequest.setOsInfo("macOS 14");
        switchRequest.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.confirmDeviceSwitch(switchRequest);
        assertTrue(response.getValid(), "设备切换应成功");

        // 3. 验证有效期没有被重置
        VerificationKey afterKey = keyMapper.selectById(key.getId());
        long expiryDiff = Math.abs(ChronoUnit.SECONDS.between(
            originalExpiresAt, afterKey.getExpiresAt()));
        assertTrue(expiryDiff < 2,
            "设备切换不应重置已有的expires_at");
        long activatedDiff = Math.abs(ChronoUnit.SECONDS.between(
            originalActivatedAt, afterKey.getActivatedAt()));
        assertTrue(activatedDiff < 2,
            "设备切换不应重置已有的activated_at");
    }

    /**
     * 测试：trial- 前缀码也应受 test 码设备限制
     */
    @Test
    public void testSameDevice_TrialKeyAfterTestKey_ShouldBeRejected() {
        // 1. 先用 test 码在设备上激活
        String testKey = "test-" + System.currentTimeMillis() + "-first";
        VerificationKey key1 = new VerificationKey();
        key1.setKeyValue(testKey);
        key1.setStatus("active");
        key1.setExpiresAt(null);
        key1.setActivatedAt(null);
        key1.setUseCount(0);
        key1.setMaxUseCount(999);
        key1.setDeviceLimit(1);
        key1.setTier("test");
        key1.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key1);

        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(testKey);
        request1.setDeviceId(testDeviceId);
        request1.setDeviceName("Test Device");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        LicenseVerifyResponse response1 = licenseService.verifyLicense(request1);
        assertTrue(response1.getValid(), "第一个test码应激活成功");

        // 2. 用 trial- 码在同一设备上应被拒绝
        String trialKey = "trial-" + System.currentTimeMillis() + "-second";
        VerificationKey key2 = new VerificationKey();
        key2.setKeyValue(trialKey);
        key2.setStatus("active");
        key2.setExpiresAt(null);
        key2.setActivatedAt(null);
        key2.setUseCount(0);
        key2.setMaxUseCount(999);
        key2.setDeviceLimit(1);
        key2.setTier("test");
        key2.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key2);

        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(trialKey);
        request2.setDeviceId(testDeviceId);
        request2.setDeviceName("Test Device");
        request2.setOsInfo("Windows 11");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertFalse(response2.getValid(), "trial-码在同一设备应被拒绝（与test码共享设备限制）");
    }

    /**
     * 测试：同一 test 码重复验证不应被误判为多码滥用
     */
    @Test
    public void testSameTestKey_RepeatVerify_ShouldSucceed() {
        // 1. test 码首次激活
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response1 = licenseService.verifyLicense(request);
        assertTrue(response1.getValid(), "首次激活应成功");

        // 2. 同一码同一设备重复验证应该成功
        LicenseVerifyResponse response2 = licenseService.verifyLicense(request);
        assertTrue(response2.getValid(), "同一test码重复验证不应被误判为多码滥用");

        // 3. 第三次验证也应该成功
        LicenseVerifyResponse response3 = licenseService.verifyLicense(request);
        assertTrue(response3.getValid(), "同一test码第三次验证仍应成功");
    }

    /**
     * 测试：不同设备使用不同 test 码互不影响
     * 设备A用 test-1，设备B用 test-2，两者都应成功
     */
    @Test
    public void testDifferentDevices_DifferentTestKeys_ShouldBothSucceed() {
        // 1. 设备A 用 test-1
        String testKey1 = "test-" + System.currentTimeMillis() + "-key1";
        String deviceA = "deviceA-" + System.currentTimeMillis();
        VerificationKey key1 = new VerificationKey();
        key1.setKeyValue(testKey1);
        key1.setStatus("active");
        key1.setExpiresAt(null);
        key1.setActivatedAt(null);
        key1.setUseCount(0);
        key1.setMaxUseCount(999);
        key1.setDeviceLimit(1);
        key1.setTier("test");
        key1.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key1);

        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(testKey1);
        request1.setDeviceId(deviceA);
        request1.setDeviceName("Device A");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        LicenseVerifyResponse response1 = licenseService.verifyLicense(request1);
        assertTrue(response1.getValid(), "设备A用test-1应成功");

        // 2. 设备B 用 test-2（不同设备，不同码）
        String testKey2 = "test-" + (System.currentTimeMillis() + 1) + "-key2";
        String deviceB = "deviceB-" + System.currentTimeMillis();
        VerificationKey key2 = new VerificationKey();
        key2.setKeyValue(testKey2);
        key2.setStatus("active");
        key2.setExpiresAt(null);
        key2.setActivatedAt(null);
        key2.setUseCount(0);
        key2.setMaxUseCount(999);
        key2.setDeviceLimit(1);
        key2.setTier("test");
        key2.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key2);

        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(testKey2);
        request2.setDeviceId(deviceB);
        request2.setDeviceName("Device B");
        request2.setOsInfo("macOS 14");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertTrue(response2.getValid(), "设备B用test-2应成功（不同设备互不影响）");
    }

    /**
     * 测试：已解绑设备的 test 码记录仍应计入限制
     * 设备A用 test-1 并解绑，再用 test-2 应被拒绝
     */
    @Test
    public void testUnboundDevice_SecondTestKey_ShouldStillBeRejected() {
        // 1. test-1 在设备上激活
        String testKey1 = "test-" + System.currentTimeMillis() + "-first";
        VerificationKey key1 = new VerificationKey();
        key1.setKeyValue(testKey1);
        key1.setStatus("active");
        key1.setExpiresAt(null);
        key1.setActivatedAt(null);
        key1.setUseCount(0);
        key1.setMaxUseCount(999);
        key1.setDeviceLimit(1);
        key1.setTier("test");
        key1.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key1);

        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(testKey1);
        request1.setDeviceId(testDeviceId);
        request1.setDeviceName("Test Device");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        licenseService.verifyLicense(request1);

        // 2. 解绑设备（模拟 test-1 过期后解绑）
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getKeyId, key1.getId())
               .eq(KeyDevice::getDeviceId, testDeviceId);
        KeyDevice device = deviceMapper.selectOne(wrapper);
        assertNotNull(device, "设备应已绑定");
        device.setIsActive(false);
        device.setUnbindAt(LocalDateTime.now());
        deviceMapper.updateById(device);

        // 3. 同一设备用 test-2 应被拒绝（解绑记录仍计入）
        String testKey2 = "test-" + (System.currentTimeMillis() + 1) + "-second";
        VerificationKey key2 = new VerificationKey();
        key2.setKeyValue(testKey2);
        key2.setStatus("active");
        key2.setExpiresAt(null);
        key2.setActivatedAt(null);
        key2.setUseCount(0);
        key2.setMaxUseCount(999);
        key2.setDeviceLimit(1);
        key2.setTier("test");
        key2.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key2);

        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(testKey2);
        request2.setDeviceId(testDeviceId);
        request2.setDeviceName("Test Device");
        request2.setOsInfo("Windows 11");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertFalse(response2.getValid(), "解绑后的test码记录仍应计入设备限制，第二个test码应被拒绝");
    }

    /**
     * 测试：已被 revoked 的授权码验证应返回失败
     */
    @Test
    public void testRevokedKey_ShouldReturnInvalid() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("revoked");
        key.setExpiresAt(LocalDateTime.now().plusDays(5));
        key.setActivatedAt(LocalDateTime.now().minusDays(2));
        key.setUseCount(1);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setRevokeReason("违规使用");
        key.setRevokedAt(LocalDateTime.now());
        key.setCreatedAt(LocalDateTime.now().minusDays(2));
        keyMapper.insert(key);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertFalse(response.getValid(), "被revoked的码应返回无效");
        assertTrue(response.getErrorMessage().contains("违规使用"),
            "应显示自定义撤销原因");
    }

    /**
     * 测试：不存在的授权码验证应返回 ERROR_KEY_NOT_FOUND
     */
    @Test
    public void testNonExistentKey_ShouldReturnNotFound() {
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("test-nonexistent-key-12345");
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertFalse(response.getValid(), "不存在的码应返回无效");
        assertEquals(LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, response.getErrorCode(),
            "错误码应为 ERROR_KEY_NOT_FOUND");
    }
}
