package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.entity.DailyDeviceStats;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.mapper.DailyDeviceStatsMapper;
import com.tecbinai.mapper.KeyDeviceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备活跃统计服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceStatsService {

    private final KeyDeviceMapper keyDeviceMapper;
    private final DailyDeviceStatsMapper statsMapper;

    /**
     * 实时查询今日活跃设备数 (DAU)
     */
    public long countTodayActiveDevices() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(KeyDevice::getLastActiveAt, todayStart)
               .eq(KeyDevice::getIsActive, true);
        return keyDeviceMapper.selectCount(wrapper);
    }

    /**
     * 实时查询近30天活跃设备数 (MAU)
     */
    public long countMonthActiveDevices() {
        LocalDateTime monthAgo = LocalDate.now().minusDays(30).atStartOfDay();
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(KeyDevice::getLastActiveAt, monthAgo)
               .eq(KeyDevice::getIsActive, true);
        return keyDeviceMapper.selectCount(wrapper);
    }

    /**
     * 查询总活跃绑定设备数
     */
    public long countTotalActiveDevices() {
        LambdaQueryWrapper<KeyDevice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KeyDevice::getIsActive, true);
        return keyDeviceMapper.selectCount(wrapper);
    }

    /**
     * 获取趋势数据（最近N天）
     */
    public List<DailyDeviceStats> getTrendData(int days) {
        LocalDate startDate = LocalDate.now().minusDays(days);
        LambdaQueryWrapper<DailyDeviceStats> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(DailyDeviceStats::getStatDate, startDate)
               .orderByAsc(DailyDeviceStats::getStatDate);
        return statsMapper.selectList(wrapper);
    }

    /**
     * 生成当日快照并写入数据库
     */
    public void snapshotDailyStats() {
        LocalDate today = LocalDate.now();

        long dau = countTodayActiveDevices();
        long mau = countMonthActiveDevices();
        long total = countTotalActiveDevices();

        // 检查今日是否已有记录
        LambdaQueryWrapper<DailyDeviceStats> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DailyDeviceStats::getStatDate, today);
        DailyDeviceStats existing = statsMapper.selectOne(wrapper);

        if (existing != null) {
            // 更新已有记录
            existing.setDau((int) dau);
            existing.setMau((int) mau);
            existing.setTotalDevices((int) total);
            statsMapper.updateById(existing);
            log.info("更新每日设备统计快照: date={}, dau={}, mau={}, total={}", today, dau, mau, total);
        } else {
            // 新增记录
            DailyDeviceStats stats = new DailyDeviceStats();
            stats.setStatDate(today);
            stats.setDau((int) dau);
            stats.setMau((int) mau);
            stats.setTotalDevices((int) total);
            statsMapper.insert(stats);
            log.info("生成每日设备统计快照: date={}, dau={}, mau={}, total={}", today, dau, mau, total);
        }
    }

    /**
     * 每天 23:55 自动生成当日快照
     */
    @Scheduled(cron = "0 55 23 * * ?")
    public void scheduledSnapshot() {
        try {
            snapshotDailyStats();
        } catch (Exception e) {
            log.error("定时生成设备统计快照失败", e);
        }
    }
}
