package com.tecbinai.service;

import com.tecbinai.dto.LicenseVerifyRequest;
import com.tecbinai.dto.LicenseVerifyResponse;
import com.tecbinai.dto.VerifyKeyResponse;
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
 * VerificationKeyService 综合测试
 *
 * 测试覆盖：
 * 1. expiresAt bug 修复：生成时为 null，首次激活时才设置
 * 2. 查询方法兼容 expiresAt=null（未激活卡密视为有效）
 * 3. revokeKey 封禁激活码
 * 4. resetDeviceBinding 重置设备绑定（不触发冷却期）
 * 5. findByKeyValue 查询激活码
 */
@SpringBootTest
@Transactional
public class VerificationKeyServiceTest {

    @Autowired
    private VerificationKeyService verificationKeyService;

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
        testKeyValue = "test-" + System.currentTimeMillis() + "-junit";
        testDeviceId = "device-" + System.currentTimeMillis();
    }

    // ==================== expiresAt bug 修复测试 ====================

    @Test
    public void testGenerateTestKey_ShouldHaveNullExpiresAt() {
        VerificationKey key = verificationKeyService.generateTestKey(1L, "ORDER-001");

        assertNotNull(key.getId(), "应成功插入数据库");
        assertNull(key.getExpiresAt(), "生成时 expiresAt 应为 null，等首次激活才设置");
        assertEquals("active", key.getStatus());
        assertTrue(key.getKeyValue().startsWith("test-"), "应以 test- 开头");
    }

    @Test
    public void testGenerateClawdKey_ShouldHaveNullExpiresAt() {
        VerificationKey key = verificationKeyService.generateClawdKey(1L, "ORDER-002");

        assertNotNull(key.getId());
        assertNull(key.getExpiresAt(), "生成时 expiresAt 应为 null");
        assertTrue(key.getKeyValue().startsWith("clawd-"));
    }

    @Test
    public void testBatchGenerateKeys_AllShouldHaveNullExpiresAt() {
        List<VerificationKey> keys = verificationKeyService.batchGenerateKeys(5, "clawd", "BATCH-001");

        assertEquals(5, keys.size());
        for (VerificationKey key : keys) {
            assertNull(key.getExpiresAt(), "批量生成的 expiresAt 应全部为 null");
            assertEquals("active", key.getStatus());
        }
    }

    @Test
    public void testFirstActivation_TestKey_ExpiryFromActivationTime() {
        // 插入未激活的 test 卡密（模拟提前 10 天生成）
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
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
        assertTrue(response.getValid(), "首次激活应成功");

        VerificationKey activated = keyMapper.selectById(key.getId());
        assertNotNull(activated.getExpiresAt(), "激活后 expiresAt 应被设置");
        assertNotNull(activated.getActivatedAt(), "激活后 activatedAt 应被设置");

        // 有效期应从激活时间（现在）开始 +7 天
        LocalDateTime expectedExpiry = activated.getActivatedAt().plusDays(7);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(activated.getExpiresAt(), expectedExpiry));
        assertTrue(secondsDiff < 5, "有效期应从激活时间+7天，误差:" + secondsDiff + "秒");

        Integer daysRemaining = response.getLicense().getDaysRemaining();
        assertTrue(daysRemaining >= 6 && daysRemaining <= 7,
            "剩余天数应接近7天，实际:" + daysRemaining);
    }

    @Test
    public void testFirstActivation_ClawdKey_ExpiryFromActivationTime() {
        String clawdKey = "clawd-" + System.currentTimeMillis() + "-junit";
        VerificationKey key = new VerificationKey();
        key.setKeyValue(clawdKey);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setActivatedAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("basic");
        key.setCreatedAt(LocalDateTime.now().minusDays(30));
        keyMapper.insert(key);

        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(clawdKey);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertTrue(response.getValid());

        VerificationKey activated = keyMapper.selectById(key.getId());
        LocalDateTime expectedExpiry = activated.getActivatedAt().plusDays(365);
        long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(activated.getExpiresAt(), expectedExpiry));
        assertTrue(secondsDiff < 5, "clawd 有效期应从激活时间+365天");

        Integer daysRemaining = response.getLicense().getDaysRemaining();
        assertTrue(daysRemaining >= 364 && daysRemaining <= 365,
            "剩余天数应接近365天，实际:" + daysRemaining);
    }

    @Test
    public void testSecondVerify_ShouldNotChangeExpiresAt() {
        // 插入已激活的卡密（3天前激活，7天有效期）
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
        device.setFirstBindAt(activatedAt);
        device.setLastActiveAt(activatedAt);
        device.setIsActive(true);
        deviceMapper.insert(device);

        // 再次验证
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Test Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse response = licenseService.verifyLicense(request);
        assertTrue(response.getValid());

        // expiresAt 不应被修改（使用秒级比较避免 H2 纳秒精度差异）
        VerificationKey reloaded = keyMapper.selectById(key.getId());
        long expiryDiffSeconds = Math.abs(ChronoUnit.SECONDS.between(expiresAt, reloaded.getExpiresAt()));
        assertTrue(expiryDiffSeconds < 2, "再次验证不应修改 expiresAt");
        long activatedDiffSeconds = Math.abs(ChronoUnit.SECONDS.between(activatedAt, reloaded.getActivatedAt()));
        assertTrue(activatedDiffSeconds < 2, "再次验证不应修改 activatedAt");
    }

    // ==================== 查询方法兼容 null expiresAt 测试 ====================

    @Test
    public void testIsValidKey_NullExpiresAt_ShouldBeValid() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        assertTrue(verificationKeyService.isValidKey(testKeyValue),
            "expiresAt=null 的 active 卡密应判定为有效");
    }

    @Test
    public void testIsValidKey_ExpiredKey_ShouldBeInvalid() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(LocalDateTime.now().minusDays(1));
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        assertFalse(verificationKeyService.isValidKey(testKeyValue),
            "已过期的卡密应判定为无效");
    }

    @Test
    public void testHasValidKey_NullExpiresAt_ShouldBeValid() {
        VerificationKey key = new VerificationKey();
        key.setUserId(1L);
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        assertTrue(verificationKeyService.hasValidKey(1L),
            "expiresAt=null 的 active 卡密应判定用户有有效key");
    }

    @Test
    public void testCountUnusedKeys_NullExpiresAt_ShouldBeCounted() {
        for (int i = 0; i < 3; i++) {
            VerificationKey key = new VerificationKey();
            key.setKeyValue("test-unused-" + System.currentTimeMillis() + "-" + i);
            key.setUserId(null);
            key.setStatus("active");
            key.setExpiresAt(null);
            key.setCreatedAt(LocalDateTime.now());
            keyMapper.insert(key);
        }

        long count = verificationKeyService.countUnusedKeys();
        assertTrue(count >= 3, "未激活卡密（expiresAt=null）应计入未使用数量，实际:" + count);
    }

    @Test
    public void testVerifyKey_NullExpiresAt_ShouldPass() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(null);
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        VerifyKeyResponse response = verificationKeyService.verifyKey(testKeyValue);
        assertTrue(response.isValid(), "未激活的 active 卡密应通过验证");
    }

    // ==================== revokeKey 测试 ====================

    @Test
    public void testRevokeKey_ActiveKey_ShouldSucceed() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        String result = verificationKeyService.revokeKey(testKeyValue, "客户退款");
        assertNull(result, "封禁应成功（返回null）");

        VerificationKey reloaded = keyMapper.selectById(key.getId());
        assertEquals("revoked", reloaded.getStatus());
        assertEquals("客户退款", reloaded.getRevokeReason());
    }

    @Test
    public void testRevokeKey_NoReason_ShouldUseDefault() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        String result = verificationKeyService.revokeKey(testKeyValue, null);
        assertNull(result);

        VerificationKey reloaded = keyMapper.selectById(key.getId());
        assertEquals("revoked", reloaded.getStatus());
        assertNotNull(reloaded.getRevokeReason(), "应有默认封禁原因");
    }

    @Test
    public void testRevokeKey_AlreadyRevoked_ShouldReturnMessage() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("revoked");
        key.setRevokeReason("已封禁");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        String result = verificationKeyService.revokeKey(testKeyValue, "再次封禁");
        assertNotNull(result, "重复封禁应返回提示信息");
        assertTrue(result.contains("已经是封禁状态"));
    }

    @Test
    public void testRevokeKey_NotExist_ShouldReturnError() {
        String result = verificationKeyService.revokeKey("nonexistent-key-12345", "测试");
        assertNotNull(result);
        assertTrue(result.contains("不存在"));
    }

    @Test
    public void testRevokeKey_EmptyKey_ShouldReturnError() {
        String result = verificationKeyService.revokeKey("", "测试");
        assertNotNull(result);
        assertTrue(result.contains("不能为空"));
    }

    // ==================== resetDeviceBinding 测试 ====================

    @Test
    public void testResetDeviceBinding_WithBoundDevices_ShouldSucceed() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setDeviceLimit(1);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        KeyDevice device = new KeyDevice();
        device.setKeyId(key.getId());
        device.setKeyValue(testKeyValue);
        device.setDeviceId(testDeviceId);
        device.setDeviceName("Test PC");
        device.setIsActive(true);
        device.setFirstBindAt(LocalDateTime.now());
        device.setLastActiveAt(LocalDateTime.now());
        deviceMapper.insert(device);

        String result = verificationKeyService.resetDeviceBinding(testKeyValue);
        assertNull(result, "重置应成功");

        KeyDevice reloaded = deviceMapper.selectById(device.getId());
        assertFalse(reloaded.getIsActive(), "设备应已解绑");
    }

    @Test
    public void testResetDeviceBinding_UnbindAtShouldBeNull_NoCooldown() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setDeviceLimit(1);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        KeyDevice device = new KeyDevice();
        device.setKeyId(key.getId());
        device.setKeyValue(testKeyValue);
        device.setDeviceId(testDeviceId);
        device.setDeviceName("Test PC");
        device.setIsActive(true);
        device.setFirstBindAt(LocalDateTime.now());
        device.setLastActiveAt(LocalDateTime.now());
        deviceMapper.insert(device);

        verificationKeyService.resetDeviceBinding(testKeyValue);

        // 核心断言：unbindAt 为 null，不触发冷却期
        KeyDevice reloaded = deviceMapper.selectById(device.getId());
        assertNull(reloaded.getUnbindAt(),
            "运营重置的 unbindAt 应为 null，不触发 24 小时冷却期");
    }

    @Test
    public void testResetDeviceBinding_UserCanRebindImmediately() {
        // 1. 插入未激活卡密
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

        // 2. 首次激活绑定设备
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(testKeyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("Old Device");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LicenseVerifyResponse firstResponse = licenseService.verifyLicense(request);
        assertTrue(firstResponse.getValid(), "首次激活应成功");

        // 3. 运营重置设备绑定
        String resetResult = verificationKeyService.resetDeviceBinding(testKeyValue);
        assertNull(resetResult, "重置应成功");

        // 4. 用户使用新设备立即重新绑定
        String newDeviceId = "newdevice-" + System.currentTimeMillis();
        LicenseVerifyRequest rebindRequest = new LicenseVerifyRequest();
        rebindRequest.setKey(testKeyValue);
        rebindRequest.setDeviceId(newDeviceId);
        rebindRequest.setDeviceName("New Device");
        rebindRequest.setOsInfo("Windows 11");
        rebindRequest.setAppVersion("2026.2.1");

        LicenseVerifyResponse rebindResponse = licenseService.verifyLicense(rebindRequest);
        assertTrue(rebindResponse.getValid(),
            "运营重置后用户应能立即重新绑定，不应有冷却期阻止");
    }

    @Test
    public void testResetDeviceBinding_NoDevices_ShouldReturnMessage() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        String result = verificationKeyService.resetDeviceBinding(testKeyValue);
        assertNotNull(result);
        assertTrue(result.contains("没有绑定"));
    }

    @Test
    public void testResetDeviceBinding_RevokedKey_ShouldReturnError() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("revoked");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        String result = verificationKeyService.resetDeviceBinding(testKeyValue);
        assertNotNull(result);
        assertTrue(result.contains("已被封禁"));
    }

    // ==================== findByKeyValue 测试 ====================

    @Test
    public void testFindByKeyValue_Exists_ShouldReturn() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        VerificationKey found = verificationKeyService.findByKeyValue(testKeyValue);
        assertNotNull(found);
        assertEquals(testKeyValue, found.getKeyValue());
    }

    @Test
    public void testFindByKeyValue_NotExists_ShouldReturnNull() {
        VerificationKey found = verificationKeyService.findByKeyValue("nonexistent-key");
        assertNull(found);
    }

    @Test
    public void testFindByKeyValue_Empty_ShouldReturnNull() {
        assertNull(verificationKeyService.findByKeyValue(null));
        assertNull(verificationKeyService.findByKeyValue(""));
        assertNull(verificationKeyService.findByKeyValue("   "));
    }

    // ==================== 对比：正常用户解绑 vs 运营重置 ====================

    @Test
    public void testNormalUnbind_ShouldHaveCooldown() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setExpiresAt(LocalDateTime.now().plusDays(30));
        key.setActivatedAt(LocalDateTime.now().minusDays(1));
        key.setUseCount(0);
        key.setMaxUseCount(999);
        key.setDeviceLimit(1);
        key.setTier("test");
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        KeyDevice device = new KeyDevice();
        device.setKeyId(key.getId());
        device.setKeyValue(testKeyValue);
        device.setDeviceId(testDeviceId);
        device.setDeviceName("Test PC");
        device.setIsActive(true);
        device.setFirstBindAt(LocalDateTime.now());
        device.setLastActiveAt(LocalDateTime.now());
        deviceMapper.insert(device);

        boolean success = licenseService.unbindDevice(testKeyValue, testDeviceId);
        assertTrue(success, "正常解绑应成功");

        KeyDevice unbound = deviceMapper.selectById(device.getId());
        assertNotNull(unbound.getUnbindAt(), "正常解绑的 unbindAt 应不为 null（有冷却期）");
    }

    @Test
    public void testAdminReset_ShouldHaveNoCooldown() {
        VerificationKey key = new VerificationKey();
        key.setKeyValue(testKeyValue);
        key.setStatus("active");
        key.setDeviceLimit(1);
        key.setCreatedAt(LocalDateTime.now());
        keyMapper.insert(key);

        KeyDevice device = new KeyDevice();
        device.setKeyId(key.getId());
        device.setKeyValue(testKeyValue);
        device.setDeviceId(testDeviceId);
        device.setDeviceName("Test PC");
        device.setIsActive(true);
        device.setFirstBindAt(LocalDateTime.now());
        device.setLastActiveAt(LocalDateTime.now());
        deviceMapper.insert(device);

        verificationKeyService.resetDeviceBinding(testKeyValue);

        KeyDevice reset = deviceMapper.selectById(device.getId());
        assertNull(reset.getUnbindAt(), "运营重置的 unbindAt 应为 null（无冷却期）");
    }
}
