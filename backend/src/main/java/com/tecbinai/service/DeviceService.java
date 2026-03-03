package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.mapper.KeyDeviceMapper;
import com.tecbinai.mapper.VerificationKeyMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 设备管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final VerificationKeyMapper keyMapper;
    private final KeyDeviceMapper deviceMapper;

    /**
     * 查询多个激活码的设备绑定信息
     *
     * @param keyValues 激活码列表（逗号分隔）
     * @return 设备绑定信息列表
     */
    public List<Map<String, Object>> queryDeviceBindings(String keyValues) {
        if (keyValues == null || keyValues.trim().isEmpty()) {
            return Collections.emptyList();
        }

        // 分割激活码
        List<String> keyList = Arrays.stream(keyValues.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        List<Map<String, Object>> results = new ArrayList<>();

        for (String keyValue : keyList) {
            Map<String, Object> keyInfo = new HashMap<>();

            // 查询激活码
            LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
            keyWrapper.eq(VerificationKey::getKeyValue, keyValue);
            VerificationKey key = keyMapper.selectOne(keyWrapper);

            keyInfo.put("keyValue", keyValue);

            if (key == null) {
                keyInfo.put("exists", false);
                keyInfo.put("message", "激活码不存在");
                results.add(keyInfo);
                continue;
            }

            keyInfo.put("exists", true);
            keyInfo.put("keyId", key.getId());
            keyInfo.put("status", key.getStatus());
            keyInfo.put("tier", key.getTier());
            keyInfo.put("deviceLimit", key.getDeviceLimit());
            keyInfo.put("activatedAt", key.getActivatedAt());
            keyInfo.put("expiresAt", key.getExpiresAt());
            keyInfo.put("deviceCleanCount", key.getDeviceCleanCount() != null ? key.getDeviceCleanCount() : 0);
            keyInfo.put("lastDeviceCleanAt", key.getLastDeviceCleanAt());

            // 计算是否可以清理（一年只能清理一次）
            boolean canClean = true;
            if (key.getLastDeviceCleanAt() != null) {
                long daysSinceLastClean = ChronoUnit.DAYS.between(key.getLastDeviceCleanAt(), LocalDateTime.now());
                canClean = daysSinceLastClean >= 365;
            }
            keyInfo.put("canClean", canClean);

            // 查询绑定的设备
            LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
            deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                    .eq(KeyDevice::getIsActive, true)
                    .orderByAsc(KeyDevice::getFirstBindAt);

            List<KeyDevice> devices = deviceMapper.selectList(deviceWrapper);

            List<Map<String, Object>> deviceList = devices.stream()
                    .map(device -> {
                        Map<String, Object> deviceInfo = new HashMap<>();
                        deviceInfo.put("deviceId", device.getDeviceId());
                        deviceInfo.put("deviceName", device.getDeviceName());
                        deviceInfo.put("osInfo", device.getOsInfo());
                        deviceInfo.put("appVersion", device.getAppVersion());
                        deviceInfo.put("firstBindAt", device.getFirstBindAt());
                        deviceInfo.put("lastActiveAt", device.getLastActiveAt());
                        return deviceInfo;
                    })
                    .collect(Collectors.toList());

            keyInfo.put("devices", deviceList);
            keyInfo.put("deviceCount", deviceList.size());

            results.add(keyInfo);
        }

        return results;
    }

    /**
     * 清理激活码的设备绑定
     *
     * @param keyValue 激活码
     * @return 是否成功
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> cleanDeviceBindings(String keyValue) {
        Map<String, Object> result = new HashMap<>();

        if (keyValue == null || keyValue.trim().isEmpty()) {
            result.put("success", false);
            result.put("message", "激活码不能为空");
            return result;
        }

        // 查询激活码
        LambdaQueryWrapper<VerificationKey> keyWrapper = new LambdaQueryWrapper<>();
        keyWrapper.eq(VerificationKey::getKeyValue, keyValue.trim());
        VerificationKey key = keyMapper.selectOne(keyWrapper);

        if (key == null) {
            result.put("success", false);
            result.put("message", "激活码不存在");
            return result;
        }

        // 检查是否可以清理（一年只能清理一次）
        if (key.getLastDeviceCleanAt() != null) {
            long daysSinceLastClean = ChronoUnit.DAYS.between(key.getLastDeviceCleanAt(), LocalDateTime.now());
            if (daysSinceLastClean < 365) {
                result.put("success", false);
                result.put("message", String.format("距离上次清理不足一年，还需要等待 %d 天", 365 - daysSinceLastClean));
                result.put("daysRemaining", 365 - daysSinceLastClean);
                return result;
            }
        }

        // 查询当前绑定的设备数
        LambdaQueryWrapper<KeyDevice> deviceWrapper = new LambdaQueryWrapper<>();
        deviceWrapper.eq(KeyDevice::getKeyId, key.getId())
                .eq(KeyDevice::getIsActive, true);
        long deviceCount = deviceMapper.selectCount(deviceWrapper);

        // 清理所有设备绑定
        LambdaUpdateWrapper<KeyDevice> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(KeyDevice::getKeyId, key.getId())
                .eq(KeyDevice::getIsActive, true)
                .set(KeyDevice::getIsActive, false)
                .set(KeyDevice::getUnbindAt, LocalDateTime.now());
        deviceMapper.update(null, updateWrapper);

        // 更新激活码的清理次数和最后清理时间
        key.setDeviceCleanCount(key.getDeviceCleanCount() != null ? key.getDeviceCleanCount() + 1 : 1);
        key.setLastDeviceCleanAt(LocalDateTime.now());
        keyMapper.updateById(key);

        log.info("清理激活码 {} 的设备绑定，共清理 {} 个设备，清理次数：{}",
                keyValue, deviceCount, key.getDeviceCleanCount());

        result.put("success", true);
        result.put("message", "设备绑定清理成功");
        result.put("cleanedDeviceCount", deviceCount);
        result.put("totalCleanCount", key.getDeviceCleanCount());

        return result;
    }
}
