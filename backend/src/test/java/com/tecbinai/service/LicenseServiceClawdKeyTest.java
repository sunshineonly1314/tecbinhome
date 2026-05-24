package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.dto.LicenseVerifyRequest;
import com.tecbinai.dto.LicenseVerifyResponse;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 测试 clawd-1739529600-fengjifeng 激活码
 */
@SpringBootTest
@Transactional
public class LicenseServiceClawdKeyTest {

    @Autowired
    private LicenseService licenseService;

    @Autowired
    private VerificationKeyMapper keyMapper;

    @Autowired
    private KeyDeviceMapper deviceMapper;

    /**
     * 测试1：验证激活码是否存在于数据库中
     */
    @Test
    public void testClawdKey_ExistsInDatabase() {
        String keyValue = "clawd-1739529600-fengjifeng";

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(wrapper);

        // 验证激活码存在
        assertNotNull(key, "激活码应该存在于数据库中");

        // 验证基本信息
        assertEquals("active", key.getStatus(), "状态应该是 active");
        assertEquals("basic", key.getTier(), "等级应该是 basic");
        assertEquals(1, key.getDeviceLimit(), "设备限制应该是 1");
        assertEquals(9999, key.getMaxUseCount(), "最大使用次数应该是 9999");
        assertEquals("热心赠送-冯继峰", key.getPurchaseOrderId(), "备注应该是：热心赠送-冯继峰");

        System.out.println("\n=== 激活码信息 ===");
        System.out.println("激活码: " + key.getKeyValue());
        System.out.println("状态: " + key.getStatus());
        System.out.println("等级: " + key.getTier());
        System.out.println("设备限制: " + key.getDeviceLimit());
        System.out.println("备注: " + key.getPurchaseOrderId());
        System.out.println("创建时间: " + key.getCreatedAt());
        System.out.println("过期时间: " + (key.getExpiresAt() != null ? key.getExpiresAt() : "未激活"));
        System.out.println("==================\n");
    }

    /**
     * 测试2：首次激活测试（模拟用户首次使用）
     */
    @Test
    public void testClawdKey_FirstActivation() {
        String keyValue = "clawd-1739529600-fengjifeng";
        String testDeviceId = "test-device-" + System.currentTimeMillis();

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            fail("激活码不存在，请先执行 generate_clawd_key.sql");
            return;
        }

        // 如果已经激活过，先清理测试数据（仅测试环境）
        if (key.getExpiresAt() != null) {
            System.out.println("注意：激活码已被激活过，当前过期时间: " + key.getExpiresAt());
            System.out.println("如需测试首次激活，请在数据库中将 expires_at 和 activated_at 设置为 NULL");
        }

        // 构建验证请求
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(keyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("测试设备-冯继峰");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        LocalDateTime beforeActivation = LocalDateTime.now();

        // 调用验证接口（首次激活）
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // 验证响应成功
        assertTrue(response.getValid(), "激活应该成功");
        assertNotNull(response.getLicense(), "应该返回授权信息");

        // 验证授权信息
        assertEquals("basic", response.getLicense().getTier(), "等级应该是 basic");
        assertEquals("基础版", response.getLicense().getTierName(), "等级名称应该是基础版");
        assertEquals("standard", response.getLicense().getKeyType(), "clawd开头应该是 standard 类型");

        // 验证设备信息
        assertNotNull(response.getDevice(), "应该返回设备信息");
        assertEquals(testDeviceId, response.getDevice().getDeviceId());
        assertEquals(1, response.getDevice().getDeviceLimit());
        assertTrue(response.getDevice().getIsCurrentBound());

        // 查询激活后的状态
        VerificationKey activatedKey = keyMapper.selectById(key.getId());

        if (key.getExpiresAt() == null) {
            // 首次激活的情况
            assertNotNull(activatedKey.getExpiresAt(), "激活后应该设置过期时间");
            assertNotNull(activatedKey.getActivatedAt(), "激活后应该设置激活时间");

            // 验证有效期是365天
            LocalDateTime expectedExpiry = activatedKey.getActivatedAt().plusDays(365);
            long secondsDiff = Math.abs(ChronoUnit.SECONDS.between(
                activatedKey.getExpiresAt(), expectedExpiry
            ));

            assertTrue(secondsDiff < 5,
                String.format("有效期应该是365天，误差: %d秒", secondsDiff));

            // 验证剩余天数
            Integer daysRemaining = response.getLicense().getDaysRemaining();
            assertTrue(daysRemaining >= 364 && daysRemaining <= 365,
                String.format("剩余天数应该接近365天，实际: %d", daysRemaining));

            System.out.println("\n=== 首次激活成功 ===");
            System.out.println("激活码: " + keyValue);
            System.out.println("激活时间: " + activatedKey.getActivatedAt());
            System.out.println("过期时间: " + activatedKey.getExpiresAt());
            System.out.println("剩余天数: " + daysRemaining + " 天");
        } else {
            // 已激活的情况
            long daysRemaining = ChronoUnit.DAYS.between(LocalDateTime.now(), activatedKey.getExpiresAt());
            System.out.println("\n=== 激活码已被使用 ===");
            System.out.println("激活码: " + keyValue);
            System.out.println("激活时间: " + activatedKey.getActivatedAt());
            System.out.println("过期时间: " + activatedKey.getExpiresAt());
            System.out.println("剩余天数: " + daysRemaining + " 天");
        }

        System.out.println("设备ID: " + testDeviceId);
        System.out.println("设备名称: " + request.getDeviceName());
        System.out.println("==================\n");
    }

    /**
     * 测试3：验证激活码功能特性
     */
    @Test
    public void testClawdKey_Features() {
        String keyValue = "clawd-1739529600-fengjifeng";
        String testDeviceId = "test-feature-" + System.currentTimeMillis();

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            fail("激活码不存在，请先执行 generate_clawd_key.sql");
            return;
        }

        // 构建验证请求
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey(keyValue);
        request.setDeviceId(testDeviceId);
        request.setDeviceName("功能测试设备");
        request.setOsInfo("Windows 11");
        request.setAppVersion("2026.2.1");

        // 调用验证接口
        LicenseVerifyResponse response = licenseService.verifyLicense(request);

        // 验证功能列表
        assertNotNull(response.getLicense().getFeatures(), "应该返回功能列表");
        assertTrue(response.getLicense().getFeatures().contains("basic_chat"),
            "应该包含 basic_chat 功能");
        assertTrue(response.getLicense().getFeatures().contains("basic_skills"),
            "应该包含 basic_skills 功能");
        assertTrue(response.getLicense().getFeatures().contains("history_7days"),
            "应该包含 history_7days 功能");

        System.out.println("\n=== 功能特性列表 ===");
        System.out.println("激活码: " + keyValue);
        System.out.println("功能列表: " + response.getLicense().getFeatures());
        System.out.println("==================\n");
    }

    /**
     * 测试4：验证设备绑定限制（单设备模式）
     */
    @Test
    public void testClawdKey_SingleDeviceLimit() {
        String keyValue = "clawd-1739529600-fengjifeng";
        String device1 = "device1-" + System.currentTimeMillis();
        String device2 = "device2-" + System.currentTimeMillis();

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            fail("激活码不存在，请先执行 generate_clawd_key.sql");
            return;
        }

        // 清理该key的所有设备绑定（仅测试环境）
        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, key.getId());
        deviceMapper.delete(deviceWrapper);

        // 第一台设备绑定
        LicenseVerifyRequest request1 = new LicenseVerifyRequest();
        request1.setKey(keyValue);
        request1.setDeviceId(device1);
        request1.setDeviceName("设备1");
        request1.setOsInfo("Windows 11");
        request1.setAppVersion("2026.2.1");

        LicenseVerifyResponse response1 = licenseService.verifyLicense(request1);
        assertTrue(response1.getValid(), "第一台设备应该绑定成功");

        System.out.println("\n=== 设备1绑定成功 ===");
        System.out.println("设备ID: " + device1);

        // 第二台设备尝试绑定（应该触发设备切换确认）
        LicenseVerifyRequest request2 = new LicenseVerifyRequest();
        request2.setKey(keyValue);
        request2.setDeviceId(device2);
        request2.setDeviceName("设备2");
        request2.setOsInfo("Windows 11");
        request2.setAppVersion("2026.2.1");

        LicenseVerifyResponse response2 = licenseService.verifyLicense(request2);
        assertFalse(response2.getValid(), "第二台设备应该需要切换确认");
        assertEquals(LicenseVerifyResponse.ERROR_DEVICE_SWITCH_REQUIRED,
            response2.getErrorCode(), "应该返回设备切换确认错误码");

        System.out.println("=== 设备2需要切换确认 ===");
        System.out.println("设备ID: " + device2);
        System.out.println("错误码: " + response2.getErrorCode());
        System.out.println("错误消息: " + response2.getErrorMessage());
        System.out.println("设备限制: 单设备模式 ✓");
        System.out.println("==================\n");
    }

    /**
     * 测试5：生成测试报告
     */
    @Test
    public void testClawdKey_GenerateReport() {
        String keyValue = "clawd-1739529600-fengjifeng";

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(wrapper);

        if (key == null) {
            System.out.println("\n❌ 激活码不存在");
            System.out.println("请先执行以下SQL生成激活码：");
            System.out.println("mysql -h <db-host> -P 3306 -u <db-user> -p <db-name> < generate_clawd_key.sql");
            fail("激活码不存在");
            return;
        }

        // 查询绑定的设备
        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getIsActive, true);
        long boundDeviceCount = deviceMapper.selectCount(deviceWrapper);

        // 生成测试报告
        System.out.println("\n╔════════════════════════════════════════════════════════════╗");
        System.out.println("║           激活码测试报告 - clawd-1739529600-fengjifeng           ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ 基本信息                                                    ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.printf("║ 激活码:      %-45s ║%n", keyValue);
        System.out.printf("║ 状态:        %-45s ║%n",
            key.getStatus().equals("active") ? "✓ 有效" : "✗ " + key.getStatus());
        System.out.printf("║ 等级:        %-45s ║%n", "basic (基础版)");
        System.out.printf("║ 类型:        %-45s ║%n", "standard (clawd开头)");
        System.out.printf("║ 有效期:      %-45s ║%n", "365天（从首次激活开始）");
        System.out.printf("║ 设备限制:    %-45s ║%n", "1台（单设备模式）");
        System.out.printf("║ 使用次数:    %-45s ║%n", "无限制 (9999次)");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ 激活状态                                                    ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");

        if (key.getActivatedAt() == null) {
            System.out.println("║ 激活状态:    未激活                                         ║");
            System.out.println("║ 激活时间:    -                                              ║");
            System.out.println("║ 过期时间:    首次激活后自动设置                             ║");
            System.out.println("║ 剩余天数:    -                                              ║");
        } else {
            long daysRemaining = ChronoUnit.DAYS.between(LocalDateTime.now(), key.getExpiresAt());
            System.out.println("║ 激活状态:    ✓ 已激活                                      ║");
            System.out.printf("║ 激活时间:    %-45s ║%n", key.getActivatedAt());
            System.out.printf("║ 过期时间:    %-45s ║%n", key.getExpiresAt());
            System.out.printf("║ 剩余天数:    %-44d天 ║%n", Math.max(0, daysRemaining));
        }

        System.out.printf("║ 绑定设备数:  %d / %d                                            ║%n",
            boundDeviceCount, key.getDeviceLimit());
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ 功能特性                                                    ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ ✓ basic_chat      - 基础对话功能                           ║");
        System.out.println("║ ✓ basic_skills    - 基础技能功能                           ║");
        System.out.println("║ ✓ history_7days   - 7天历史记录                            ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ 备注信息                                                    ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.printf("║ 备注:        %-45s ║%n", key.getPurchaseOrderId());
        System.out.printf("║ 创建时间:    %-45s ║%n", key.getCreatedAt());
        System.out.println("╠════════════════════════════════════════════════════════════╣");
        System.out.println("║ 结论                                                        ║");
        System.out.println("╠════════════════════════════════════════════════════════════╣");

        boolean isValid = "active".equals(key.getStatus()) &&
                         (key.getExpiresAt() == null || key.getExpiresAt().isAfter(LocalDateTime.now()));

        if (isValid) {
            System.out.println("║ ✓ 激活码有效，可以正常使用                                 ║");
        } else {
            System.out.println("║ ✗ 激活码无效或已过期                                       ║");
        }

        System.out.println("╚════════════════════════════════════════════════════════════╝\n");

        assertTrue(isValid, "激活码应该是有效的");
    }
}
