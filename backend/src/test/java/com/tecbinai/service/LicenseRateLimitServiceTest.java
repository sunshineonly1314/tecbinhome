package com.tecbinai.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LicenseRateLimitService 单元测试（安全加固 - 三维限流）
 *
 * 覆盖范围：
 * - licenseKey 格式预校验
 * - IP 维度限流（窗口失败 + 连续失败）
 * - Key 维度限流（hash 存储）
 * - Device 维度限流（hash 存储）
 * - 综合封锁检查
 * - 成功后重置连续失败计数
 */
class LicenseRateLimitServiceTest {

    private LicenseRateLimitService service;

    @BeforeEach
    void setUp() {
        service = new LicenseRateLimitService();
    }

    // ==================== 格式校验测试 ====================

    @Test
    @DisplayName("格式校验 - 合法格式 clawd 前缀")
    void validFormat_ClawdKey() {
        assertTrue(service.isValidKeyFormat("clawd-test-1234-5678-abcd"));
    }

    @Test
    @DisplayName("格式校验 - 合法格式 test 前缀")
    void validFormat_TestKey() {
        assertTrue(service.isValidKeyFormat("test-abc-1234"));
    }

    @Test
    @DisplayName("格式校验 - 合法格式最短8位")
    void validFormat_MinLength() {
        assertTrue(service.isValidKeyFormat("abcd1234"));
    }

    @Test
    @DisplayName("格式校验 - 合法格式含下划线和连字符")
    void validFormat_WithSpecialChars() {
        assertTrue(service.isValidKeyFormat("key_test-123-abc"));
    }

    @Test
    @DisplayName("格式校验 - null 非法")
    void invalidFormat_Null() {
        assertFalse(service.isValidKeyFormat(null));
    }

    @Test
    @DisplayName("格式校验 - 空字符串非法")
    void invalidFormat_Empty() {
        assertFalse(service.isValidKeyFormat(""));
    }

    @Test
    @DisplayName("格式校验 - 太短非法（<8位）")
    void invalidFormat_TooShort() {
        assertFalse(service.isValidKeyFormat("abc123"));
    }

    @Test
    @DisplayName("格式校验 - 含特殊字符非法")
    void invalidFormat_SpecialChars() {
        assertFalse(service.isValidKeyFormat("key@#$%1234"));
    }

    @Test
    @DisplayName("格式校验 - 含空格非法")
    void invalidFormat_WithSpaces() {
        assertFalse(service.isValidKeyFormat("key test 1234"));
    }

    @Test
    @DisplayName("格式校验 - SQL注入尝试非法")
    void invalidFormat_SqlInjection() {
        assertFalse(service.isValidKeyFormat("' OR 1=1; --"));
    }

    @Test
    @DisplayName("格式校验 - 超长非法（>256位）")
    void invalidFormat_TooLong() {
        String longKey = "a".repeat(257);
        assertFalse(service.isValidKeyFormat(longKey));
    }

    @Test
    @DisplayName("格式校验 - 恰好256位合法")
    void validFormat_MaxLength() {
        String maxKey = "a".repeat(256);
        assertTrue(service.isValidKeyFormat(maxKey));
    }

    // ==================== IP 维度限流测试 ====================

    @Test
    @DisplayName("IP限流 - 初始状态未被封锁")
    void ip_initialState_NotBlocked() {
        assertFalse(service.isBlocked("192.168.1.1"));
    }

    @Test
    @DisplayName("IP限流 - 窗口失败30次触发封锁")
    void ip_windowFailure_30Times_Blocked() {
        String ip = "10.0.0.1";
        for (int i = 0; i < 30; i++) {
            service.recordVerifyFailure(ip);
        }
        assertTrue(service.isBlocked(ip));
    }

    @Test
    @DisplayName("IP限流 - 窗口失败9次未触发任何封锁（低于窗口30和连续10）")
    void ip_windowFailure_9Times_NotBlocked() {
        String ip = "10.0.0.2";
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip);
        }
        assertFalse(service.isBlocked(ip));
    }

    @Test
    @DisplayName("IP限流 - 连续失败10次触发硬封锁")
    void ip_consecutiveFailure_10Times_HardBlocked() {
        String ip = "10.0.0.3";
        for (int i = 0; i < 10; i++) {
            service.recordVerifyFailure(ip);
        }
        assertTrue(service.isBlocked(ip));
    }

    @Test
    @DisplayName("IP限流 - 连续失败9次未触发")
    void ip_consecutiveFailure_9Times_NotBlocked() {
        String ip = "10.0.0.4";
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip);
        }
        assertFalse(service.isBlocked(ip));
    }

    @Test
    @DisplayName("IP限流 - 成功后重置连续计数不触发硬封锁")
    void ip_successResets_ConsecutiveCount() {
        String ip = "10.0.0.5";
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip);
        }
        service.recordVerifySuccess(ip);
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip);
        }
        // 连续只有9次（被成功重置），窗口累计18次（<30）
        assertFalse(service.isBlocked(ip));
    }

    @Test
    @DisplayName("IP限流 - 不同IP互不影响")
    void ip_differentIps_Independent() {
        String ip1 = "192.168.1.100";
        String ip2 = "192.168.1.200";
        for (int i = 0; i < 30; i++) {
            service.recordVerifyFailure(ip1);
        }
        assertTrue(service.isBlocked(ip1));
        assertFalse(service.isBlocked(ip2));
    }

    // ==================== Key 维度限流测试 ====================

    @Test
    @DisplayName("Key限流 - 初始状态未被封锁")
    void key_initialState_NotBlocked() {
        assertFalse(service.isKeyBlocked("test-key-12345678"));
    }

    @Test
    @DisplayName("Key限流 - 失败20次触发封锁")
    void key_failure_20Times_Blocked() {
        String key = "clawd-attack-key-test";
        String ip = "10.0.0.100";
        for (int i = 0; i < 20; i++) {
            service.recordVerifyFailure(ip, key, null);
        }
        assertTrue(service.isKeyBlocked(key));
    }

    @Test
    @DisplayName("Key限流 - 失败19次未触发封锁")
    void key_failure_19Times_NotBlocked() {
        String key = "clawd-safe-key-test1";
        String ip = "10.0.0.101";
        for (int i = 0; i < 19; i++) {
            service.recordVerifyFailure(ip, key, null);
        }
        assertFalse(service.isKeyBlocked(key));
    }

    @Test
    @DisplayName("Key限流 - hash存储相同key不同IP累加")
    void key_hash_AccumulatesAcrossIps() {
        String key = "clawd-shared-key-9999";
        for (int i = 0; i < 20; i++) {
            service.recordVerifyFailure("ip-" + i, key, null);
        }
        assertTrue(service.isKeyBlocked(key));
    }

    // ==================== Device 维度限流测试 ====================

    @Test
    @DisplayName("Device限流 - 初始状态未被封锁")
    void device_initialState_NotBlocked() {
        assertFalse(service.isDeviceBlocked("device-id-12345678"));
    }

    @Test
    @DisplayName("Device限流 - 失败10次触发封锁")
    void device_failure_10Times_Blocked() {
        String deviceId = "malicious-device-001";
        String ip = "10.0.0.200";
        for (int i = 0; i < 10; i++) {
            service.recordVerifyFailure(ip, null, deviceId);
        }
        assertTrue(service.isDeviceBlocked(deviceId));
    }

    @Test
    @DisplayName("Device限流 - 失败9次未触发封锁")
    void device_failure_9Times_NotBlocked() {
        String deviceId = "safe-device-001xxxx";
        String ip = "10.0.0.201";
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip, null, deviceId);
        }
        assertFalse(service.isDeviceBlocked(deviceId));
    }

    // ==================== 综合封锁检查测试 ====================

    @Test
    @DisplayName("综合封锁 - 所有维度均正常未封锁")
    void anyBlocked_allClear_NotBlocked() {
        assertFalse(service.isAnyBlocked("1.2.3.4", "key-12345678", "device-12345678"));
    }

    @Test
    @DisplayName("综合封锁 - 仅IP被封返回true")
    void anyBlocked_onlyIpBlocked_ReturnsTrue() {
        String ip = "blocked-ip-test1";
        for (int i = 0; i < 30; i++) {
            service.recordVerifyFailure(ip);
        }
        assertTrue(service.isAnyBlocked(ip, "clean-key-12345678", "clean-device-12345678"));
    }

    @Test
    @DisplayName("综合封锁 - 仅Key被封返回true")
    void anyBlocked_onlyKeyBlocked_ReturnsTrue() {
        String key = "blocked-key-test123";
        for (int i = 0; i < 20; i++) {
            service.recordVerifyFailure("ip-any-" + i, key, null);
        }
        assertTrue(service.isAnyBlocked("clean-ip", key, "clean-device-12345678"));
    }

    @Test
    @DisplayName("综合封锁 - 仅Device被封返回true")
    void anyBlocked_onlyDeviceBlocked_ReturnsTrue() {
        String device = "blocked-device-test1";
        for (int i = 0; i < 10; i++) {
            service.recordVerifyFailure("ip-any-" + i, null, device);
        }
        assertTrue(service.isAnyBlocked("clean-ip", "clean-key-12345678", device));
    }

    @Test
    @DisplayName("综合封锁 - 三维同时记录各维度独立计数")
    void anyBlocked_threeDimensional_IndependentCounting() {
        String ip = "multi-dim-ip-test1";
        String key = "multi-dim-key-test12";
        String device = "multi-dim-device-test";
        for (int i = 0; i < 9; i++) {
            service.recordVerifyFailure(ip, key, device);
        }
        assertFalse(service.isAnyBlocked(ip, key, device));

        // 第10次 → device 触发（阈值10），同时 IP 连续失败10次也触发硬封锁
        service.recordVerifyFailure(ip, key, device);
        assertTrue(service.isDeviceBlocked(device));
        assertTrue(service.isBlocked(ip)); // IP 连续失败10次 → 硬封锁
        assertTrue(service.isAnyBlocked(ip, key, device));
        // Key 只有 10 次（<20），不被封
        assertFalse(service.isKeyBlocked(key));
    }

    // ==================== 兼容性测试 ====================

    @Test
    @DisplayName("兼容 - 单参数recordVerifyFailure仅记录IP")
    void compat_singleParam_OnlyRecordsIp() {
        String ip = "compat-ip-test1";
        for (int i = 0; i < 30; i++) {
            service.recordVerifyFailure(ip);
        }
        assertTrue(service.isBlocked(ip));
    }

    @Test
    @DisplayName("兼容 - 三参数key/device为null时不崩溃")
    void compat_nullKeyDevice_NoCrash() {
        assertDoesNotThrow(() -> {
            for (int i = 0; i < 10; i++) {
                service.recordVerifyFailure("some-ip", null, null);
            }
        });
    }
}
