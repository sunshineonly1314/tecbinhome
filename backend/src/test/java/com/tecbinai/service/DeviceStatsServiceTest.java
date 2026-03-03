package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.entity.DailyDeviceStats;
import com.tecbinai.entity.KeyDevice;
import com.tecbinai.mapper.DailyDeviceStatsMapper;
import com.tecbinai.mapper.KeyDeviceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * DeviceStatsService 单元测试
 */
@ExtendWith(MockitoExtension.class)
class DeviceStatsServiceTest {

    @Mock
    private KeyDeviceMapper keyDeviceMapper;

    @Mock
    private DailyDeviceStatsMapper statsMapper;

    @InjectMocks
    private DeviceStatsService deviceStatsService;

    // ==================== countTodayActiveDevices ====================

    @Test
    @DisplayName("countTodayActiveDevices - 有活跃设备时返回正确数量")
    void countTodayActiveDevices_withActiveDevices() {
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(5L);

        long result = deviceStatsService.countTodayActiveDevices();

        assertEquals(5L, result);
        verify(keyDeviceMapper).selectCount(any(LambdaQueryWrapper.class));
    }

    @Test
    @DisplayName("countTodayActiveDevices - 无活跃设备时返回0")
    void countTodayActiveDevices_noActiveDevices() {
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);

        long result = deviceStatsService.countTodayActiveDevices();

        assertEquals(0L, result);
    }

    // ==================== countMonthActiveDevices ====================

    @Test
    @DisplayName("countMonthActiveDevices - 返回近30天活跃设备数")
    void countMonthActiveDevices_returnsCorrectCount() {
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(42L);

        long result = deviceStatsService.countMonthActiveDevices();

        assertEquals(42L, result);
        verify(keyDeviceMapper).selectCount(any(LambdaQueryWrapper.class));
    }

    // ==================== countTotalActiveDevices ====================

    @Test
    @DisplayName("countTotalActiveDevices - 返回全部活跃设备数")
    void countTotalActiveDevices_returnsCorrectCount() {
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(100L);

        long result = deviceStatsService.countTotalActiveDevices();

        assertEquals(100L, result);
    }

    // ==================== getTrendData ====================

    @Test
    @DisplayName("getTrendData - 返回指定天数的趋势数据")
    void getTrendData_returnsCorrectData() {
        DailyDeviceStats stat1 = new DailyDeviceStats();
        stat1.setStatDate(LocalDate.now().minusDays(2));
        stat1.setDau(10);
        stat1.setMau(50);
        stat1.setTotalDevices(80);

        DailyDeviceStats stat2 = new DailyDeviceStats();
        stat2.setStatDate(LocalDate.now().minusDays(1));
        stat2.setDau(12);
        stat2.setMau(52);
        stat2.setTotalDevices(82);

        when(statsMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Arrays.asList(stat1, stat2));

        List<DailyDeviceStats> result = deviceStatsService.getTrendData(7);

        assertEquals(2, result.size());
        assertEquals(10, result.get(0).getDau());
        assertEquals(12, result.get(1).getDau());
        verify(statsMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    @DisplayName("getTrendData - 无数据时返回空列表")
    void getTrendData_emptyWhenNoData() {
        when(statsMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());

        List<DailyDeviceStats> result = deviceStatsService.getTrendData(7);

        assertTrue(result.isEmpty());
    }

    // ==================== snapshotDailyStats ====================

    @Test
    @DisplayName("snapshotDailyStats - 首次生成快照时执行 insert")
    void snapshotDailyStats_insertsWhenNoExistingRecord() {
        // mock: 无已有记录
        when(statsMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        // mock: DAU=3, MAU=20, Total=50
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class)))
                .thenReturn(3L)   // countTodayActiveDevices
                .thenReturn(20L)  // countMonthActiveDevices
                .thenReturn(50L); // countTotalActiveDevices
        when(statsMapper.insert(any(DailyDeviceStats.class))).thenReturn(1);

        deviceStatsService.snapshotDailyStats();

        // 验证执行了 insert 而非 update
        verify(statsMapper).insert(any(DailyDeviceStats.class));
        verify(statsMapper, never()).updateById(any());

        // 验证插入的数据正确
        ArgumentCaptor<DailyDeviceStats> captor = ArgumentCaptor.forClass(DailyDeviceStats.class);
        verify(statsMapper).insert(captor.capture());
        DailyDeviceStats inserted = captor.getValue();
        assertEquals(LocalDate.now(), inserted.getStatDate());
        assertEquals(3, inserted.getDau());
        assertEquals(20, inserted.getMau());
        assertEquals(50, inserted.getTotalDevices());
    }

    @Test
    @DisplayName("snapshotDailyStats - 已有记录时执行 update")
    void snapshotDailyStats_updatesWhenRecordExists() {
        // mock: 已有记录
        DailyDeviceStats existing = new DailyDeviceStats();
        existing.setId(1L);
        existing.setStatDate(LocalDate.now());
        existing.setDau(1);
        existing.setMau(10);
        existing.setTotalDevices(30);
        when(statsMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(existing);

        // mock: 新的统计值 DAU=5, MAU=25, Total=55
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class)))
                .thenReturn(5L)
                .thenReturn(25L)
                .thenReturn(55L);
        when(statsMapper.updateById(any(DailyDeviceStats.class))).thenReturn(1);

        deviceStatsService.snapshotDailyStats();

        // 验证执行了 update 而非 insert
        verify(statsMapper).updateById(any(DailyDeviceStats.class));
        verify(statsMapper, never()).insert(any());

        // 验证更新后的数据正确
        assertEquals(5, existing.getDau());
        assertEquals(25, existing.getMau());
        assertEquals(55, existing.getTotalDevices());
    }

    // ==================== scheduledSnapshot ====================

    @Test
    @DisplayName("scheduledSnapshot - 异常不向外抛出")
    void scheduledSnapshot_catchesExceptions() {
        // mock: 让 selectCount 抛异常
        when(keyDeviceMapper.selectCount(any(LambdaQueryWrapper.class)))
                .thenThrow(new RuntimeException("DB connection failed"));

        // 不应该抛出异常
        assertDoesNotThrow(() -> deviceStatsService.scheduledSnapshot());
    }
}
