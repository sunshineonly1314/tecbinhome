package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.entity.DailyDeviceStats;
import com.tecbinai.entity.User;
import com.tecbinai.service.DeviceStatsService;
import com.tecbinai.service.UserService;
import com.tecbinai.service.VerificationKeyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * AdminController DAU/MAU 相关端点单元测试
 */
@ExtendWith(MockitoExtension.class)
class AdminControllerStatsTest {

    @Mock
    private UserService userService;

    @Mock
    private VerificationKeyService keyService;

    @Mock
    private DeviceStatsService deviceStatsService;

    @InjectMocks
    private AdminController adminController;

    private User adminUser;
    private User normalUser;

    @BeforeEach
    void setUp() {
        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setUsername("admin");

        normalUser = new User();
        normalUser.setId(2L);
        normalUser.setUsername("testuser");
    }

    // ==================== /admin/stats 包含 dau/mau ====================

    @Test
    @DisplayName("getStats - admin 用户获取统计数据包含 dau 和 mau")
    void getStats_containsDauAndMau() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));
        when(userService.countAllUsers()).thenReturn(100L);
        when(userService.countTodayLoginUsers()).thenReturn(10L);
        when(deviceStatsService.countTodayActiveDevices()).thenReturn(25L);
        when(deviceStatsService.countMonthActiveDevices()).thenReturn(80L);

        Result<?> result = adminController.getStats(1L);

        assertEquals(200, result.getCode());
        @SuppressWarnings("unchecked")
        Map<String, Object> data = (Map<String, Object>) result.getData();
        assertEquals(100L, data.get("totalUsers"));
        assertEquals(10L, data.get("todayLoginCount"));
        assertEquals(25L, data.get("dau"));
        assertEquals(80L, data.get("mau"));
    }

    @Test
    @DisplayName("getStats - 非 admin 用户被拒绝")
    void getStats_nonAdminDenied() {
        when(userService.findById(2L)).thenReturn(Optional.of(normalUser));

        Result<?> result = adminController.getStats(2L);

        assertEquals(400, result.getCode());
        assertEquals("无权访问", result.getMessage());
    }

    // ==================== /admin/device-stats/trend ====================

    @Test
    @DisplayName("getDeviceStatsTrend - 返回7天趋势数据")
    void getDeviceStatsTrend_returns7DaysTrend() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));

        DailyDeviceStats stat1 = new DailyDeviceStats();
        stat1.setStatDate(LocalDate.of(2026, 2, 18));
        stat1.setDau(10);
        stat1.setMau(50);
        stat1.setTotalDevices(80);

        DailyDeviceStats stat2 = new DailyDeviceStats();
        stat2.setStatDate(LocalDate.of(2026, 2, 19));
        stat2.setDau(15);
        stat2.setMau(55);
        stat2.setTotalDevices(85);

        when(deviceStatsService.getTrendData(7)).thenReturn(Arrays.asList(stat1, stat2));

        Result<?> result = adminController.getDeviceStatsTrend(1L, 7);

        assertEquals(200, result.getCode());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) result.getData();
        assertEquals(2, data.size());
        assertEquals("2026-02-18", data.get(0).get("date"));
        assertEquals(10, data.get(0).get("dau"));
        assertEquals(50, data.get(0).get("mau"));
        assertEquals(80, data.get(0).get("totalDevices"));
        assertEquals("2026-02-19", data.get(1).get("date"));
        assertEquals(15, data.get(1).get("dau"));
    }

    @Test
    @DisplayName("getDeviceStatsTrend - 非 admin 用户被拒绝")
    void getDeviceStatsTrend_nonAdminDenied() {
        when(userService.findById(2L)).thenReturn(Optional.of(normalUser));

        Result<?> result = adminController.getDeviceStatsTrend(2L, 7);

        assertEquals(400, result.getCode());
        verify(deviceStatsService, never()).getTrendData(anyInt());
    }

    @Test
    @DisplayName("getDeviceStatsTrend - 超出范围的 days 参数被修正为7")
    void getDeviceStatsTrend_invalidDaysCorrected() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));
        when(deviceStatsService.getTrendData(7)).thenReturn(List.of());

        // days=200 超出范围，应被修正为 7
        Result<?> result = adminController.getDeviceStatsTrend(1L, 200);

        assertEquals(200, result.getCode());
        verify(deviceStatsService).getTrendData(7);
    }

    @Test
    @DisplayName("getDeviceStatsTrend - days=0 被修正为7")
    void getDeviceStatsTrend_zeroDaysCorrected() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));
        when(deviceStatsService.getTrendData(7)).thenReturn(List.of());

        Result<?> result = adminController.getDeviceStatsTrend(1L, 0);

        assertEquals(200, result.getCode());
        verify(deviceStatsService).getTrendData(7);
    }

    @Test
    @DisplayName("getDeviceStatsTrend - days=30 正常传递")
    void getDeviceStatsTrend_30DaysPassedThrough() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));
        when(deviceStatsService.getTrendData(30)).thenReturn(List.of());

        Result<?> result = adminController.getDeviceStatsTrend(1L, 30);

        assertEquals(200, result.getCode());
        verify(deviceStatsService).getTrendData(30);
    }

    // ==================== /admin/device-stats/snapshot ====================

    @Test
    @DisplayName("triggerSnapshot - admin 用户可手动触发快照")
    void triggerSnapshot_adminCanTrigger() {
        when(userService.findById(1L)).thenReturn(Optional.of(adminUser));

        Result<?> result = adminController.triggerSnapshot(1L);

        assertEquals(200, result.getCode());
        assertEquals("快照生成成功", result.getData());
        verify(deviceStatsService).snapshotDailyStats();
    }

    @Test
    @DisplayName("triggerSnapshot - 非 admin 用户被拒绝")
    void triggerSnapshot_nonAdminDenied() {
        when(userService.findById(2L)).thenReturn(Optional.of(normalUser));

        Result<?> result = adminController.triggerSnapshot(2L);

        assertEquals(400, result.getCode());
        verify(deviceStatsService, never()).snapshotDailyStats();
    }
}
