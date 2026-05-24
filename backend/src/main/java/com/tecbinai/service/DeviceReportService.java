package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.dto.DeviceReportRequest;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.mapper.KeyDeviceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 设备上报服务（免费试用版统计）
 * 按 deviceId 做 upsert：存在则更新 lastActiveAt，不存在则新增
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceReportService {

    private final KeyDeviceMapper keyDeviceMapper;

    /**
     * 处理设备上报
     * 复用 key_devices 表，keyId=0 / keyValue="TRIAL_REPORT" 标识为试用上报设备
     */
    public void report(DeviceReportRequest request) {
        String deviceId = request.getDeviceId();
        LocalDateTime now = LocalDateTime.now();

        // 查找是否已有该 deviceId 的试用上报记录
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getDeviceId, deviceId)
               .eq(KeyDevice::getKeyValue, "TRIAL_REPORT");
        KeyDevice existing = keyDeviceMapper.selectOne(wrapper);

        if (existing != null) {
            // 更新活跃时间和设备信息
            existing.setLastActiveAt(now);
            existing.setDeviceName(request.getDeviceName());
            existing.setOsInfo(request.getOsInfo());
            existing.setAppVersion(request.getAppVersion());
            keyDeviceMapper.updateById(existing);
            log.debug("设备上报更新: deviceId={}, appVersion={}", deviceId, request.getAppVersion());
        } else {
            // 新增设备记录
            KeyDevice device = new KeyDevice();
            device.setKeyId(0L);
            device.setKeyValue("TRIAL_REPORT");
            device.setDeviceId(deviceId);
            device.setDeviceName(request.getDeviceName());
            device.setOsInfo(request.getOsInfo());
            device.setAppVersion(request.getAppVersion());
            device.setFirstBindAt(now);
            device.setLastActiveAt(now);
            device.setIsActive(true);
            keyDeviceMapper.insert(device);
            log.info("新设备上报注册: deviceId={}, deviceName={}, os={}, version={}",
                    deviceId, request.getDeviceName(), request.getOsInfo(), request.getAppVersion());
        }
    }
}
