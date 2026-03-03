package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 清空指定激活码的所有设备绑定
 */
@SpringBootTest
public class UnbindDevicesTest {

    @Autowired
    private VerificationKeyMapper keyMapper;

    @Autowired
    private KeyDeviceMapper deviceMapper;

    @Test
    public void unbindAllDevices() {
        String keyValue = "clawd-1769674484799-eafbe293";

        System.out.println("\n╔════════════════════════════════════════════════════════════╗");
        System.out.println("║              清空激活码设备绑定                             ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝\n");

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
        keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
        VerificationKey key = keyMapper.selectOne(keyWrapper);

        if (key == null) {
            System.out.println("❌ 激活码不存在: " + keyValue);
            return;
        }

        System.out.println("激活码: " + keyValue);
        System.out.println("状态: " + key.getStatus());
        System.out.println("设备限制: " + key.getDeviceLimit());

        // 查询当前绑定的设备
        LambdaQueryWrapper<KeyDevice> deviceQueryWrapper = new LambdaQueryWrapper<>();
        deviceQueryWrapper.eq(KeyDevice::getKeyId, key.getId())
                          .eq(KeyDevice::getIsActive, true);

        List<KeyDevice> devices = deviceMapper.selectList(deviceQueryWrapper);
        int deviceCount = devices.size();

        System.out.println("\n当前绑定设备数: " + deviceCount);

        if (deviceCount == 0) {
            System.out.println("✓ 没有需要清空的设备");
            return;
        }

        System.out.println("\n即将清空以下设备:");
        for (int i = 0; i < devices.size(); i++) {
            KeyDevice device = devices.get(i);
            System.out.println("  " + (i + 1) + ". " + device.getDeviceName() +
                             " (ID: " + device.getDeviceId() + ")");
        }

        // 将所有设备标记为不活跃（解绑）
        LambdaUpdateWrapper<KeyDevice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getIsActive, true)
                     .set(KeyDevice::getIsActive, false)
                     .set(KeyDevice::getUnbindAt, LocalDateTime.now());

        int updatedCount = deviceMapper.update(null, updateWrapper);

        System.out.println("\n━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        System.out.println("✓ 成功清空 " + updatedCount + " 个设备绑定");
        System.out.println("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");

        // 验证清空结果
        LambdaQueryWrapper<KeyDevice> verifyWrapper = new LambdaQueryWrapper<>();
        verifyWrapper.eq(KeyDevice::getKeyId, key.getId())
                     .eq(KeyDevice::getIsActive, true);

        long remainingCount = deviceMapper.selectCount(verifyWrapper);
        System.out.println("验证: 剩余活跃设备数 = " + remainingCount);

        if (remainingCount == 0) {
            System.out.println("✓ 所有设备已成功清空");
        } else {
            System.out.println("⚠ 警告: 仍有 " + remainingCount + " 个设备未清空");
        }
    }
}
