package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Arrays;
import java.util.List;

/**
 * 查询指定激活码的设备绑定情况
 */
@SpringBootTest
public class QueryDeviceBindingsTest {

    @Autowired
    private VerificationKeyMapper keyMapper;

    @Autowired
    private KeyDeviceMapper deviceMapper;

    @Test
    public void queryDeviceBindings() {
        List<String> keysToQuery = Arrays.asList(
            "clawd-1769674484799-eafbe293",
            "clawd-1769674487810-ee16da77"
        );

        System.out.println("\n╔════════════════════════════════════════════════════════════╗");
        System.out.println("║              激活码设备绑定情况查询                         ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝\n");

        for (String keyValue : keysToQuery) {
            // 查询激活码
            LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
            keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
            VerificationKey key = keyMapper.selectOne(keyWrapper);

            System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
            System.out.println("激活码: " + keyValue);

            if (key == null) {
                System.out.println("状态: ❌ 不存在");
                System.out.println();
                continue;
            }

            System.out.println("状态: " + key.getStatus());
            System.out.println("等级: " + key.getTier());
            System.out.println("设备限制: " + key.getDeviceLimit());
            System.out.println("激活时间: " + (key.getActivatedAt() != null ? key.getActivatedAt() : "未激活"));
            System.out.println("过期时间: " + (key.getExpiresAt() != null ? key.getExpiresAt() : "未激活"));

            // 查询绑定的设备
            LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
            deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                         .eq(KeyDevice::getIsActive, true)
                         .orderByAsc(KeyDevice::getFirstBindAt);

            List<KeyDevice> devices = deviceMapper.selectList(deviceWrapper);
            int deviceCount = devices.size();

            System.out.println("\n绑定设备数: " + deviceCount + " / " + key.getDeviceLimit());

            if (deviceCount > 0) {
                System.out.println("\n设备详情:");
                for (int i = 0; i < devices.size(); i++) {
                    KeyDevice device = devices.get(i);
                    System.out.println("  " + (i + 1) + ". 设备ID: " + device.getDeviceId());
                    System.out.println("     设备名: " + device.getDeviceName());
                    System.out.println("     操作系统: " + device.getOsInfo());
                    System.out.println("     绑定时间: " + device.getFirstBindAt());
                    System.out.println("     最后活跃: " + device.getLastActiveAt());
                    if (i < devices.size() - 1) {
                        System.out.println();
                    }
                }
            } else {
                System.out.println("无绑定设备");
            }

            System.out.println();
        }

        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
    }
}
