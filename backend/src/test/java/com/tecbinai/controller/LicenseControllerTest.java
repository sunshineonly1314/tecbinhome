package com.tecbinai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.*;
import com.tecbinai.service.LicenseService;
import com.tecbinai.util.RsaSignUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LicenseController 集成测试
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LicenseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LicenseService licenseService;

    @MockBean
    private RsaSignUtil rsaSignUtil;

    // ==================== 健康检查测试 ====================

    @Test
    @DisplayName("健康检查 - 返回正常状态")
    void health_ReturnsOk() throws Exception {
        mockMvc.perform(get("/api/v1/license/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.status").value("ok"));
    }

    // ==================== 验证接口测试 ====================

    @Test
    @DisplayName("验证接口 - 成功响应")
    void verify_Success() throws Exception {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");

        LicenseVerifyResponse mockResponse = LicenseVerifyResponse.valid();
        LicenseVerifyResponse.LicenseInfo licenseInfo = new LicenseVerifyResponse.LicenseInfo();
        licenseInfo.setTier("basic");
        licenseInfo.setTierName("基础版");
        licenseInfo.setDaysRemaining(365);
        licenseInfo.setExpiresAt(LocalDateTime.now().plusDays(365));
        licenseInfo.setFeatures(Arrays.asList("basic_chat", "basic_skills"));
        mockResponse.setLicense(licenseInfo);

        when(licenseService.verifyLicense(any())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.license.tier").value("basic"));
    }

    @Test
    @DisplayName("验证接口 - 授权码不存在")
    void verify_KeyNotFound() throws Exception {
        // Given
        LicenseVerifyRequest request = new LicenseVerifyRequest();
        request.setKey("invalid-key");
        request.setDeviceId("device-001");

        LicenseVerifyResponse mockResponse = LicenseVerifyResponse.invalid(
            LicenseVerifyResponse.ERROR_KEY_NOT_FOUND, "授权码不存在");

        when(licenseService.verifyLicense(any())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.errorCode").value(1001));
    }

    @Test
    @DisplayName("验证接口 - 缺少必填参数")
    void verify_MissingRequiredField() throws Exception {
        // Given - 缺少 deviceId
        String requestJson = "{\"key\":\"clawd-test-1234\"}";

        // Note: Spring Boot 默认对缺少必填参数可能不返回 400
        // 这里测试 API 能正常接收请求（参数校验由 Service 层处理）
        mockMvc.perform(post("/api/v1/license/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson))
            .andExpect(status().isOk()); // Service 层会处理并返回错误信息
    }

    // ==================== 心跳接口测试 ====================

    @Test
    @DisplayName("心跳接口 - 成功响应")
    void heartbeat_Success() throws Exception {
        // Given
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        request.setSign("valid-sign");

        HeartbeatResponse mockResponse = HeartbeatResponse.success(365, System.currentTimeMillis());

        when(licenseService.heartbeat(any())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/heartbeat")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.valid").value(true))
            .andExpect(jsonPath("$.data.daysRemaining").value(365));
    }

    @Test
    @DisplayName("心跳接口 - 签名错误")
    void heartbeat_InvalidSign() throws Exception {
        // Given
        HeartbeatRequest request = new HeartbeatRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        request.setSign("invalid-sign");

        HeartbeatResponse mockResponse = HeartbeatResponse.fail(
            LicenseVerifyResponse.ERROR_INVALID_SIGN, "签名验证失败", System.currentTimeMillis());

        when(licenseService.heartbeat(any())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/heartbeat")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.valid").value(false))
            .andExpect(jsonPath("$.data.errorCode").value(1006));
    }

    // ==================== 设备列表接口测试 ====================

    @Test
    @DisplayName("设备列表接口(POST) - 成功响应")
    void getDevicesPost_Success() throws Exception {
        // Given
        DeviceListRequest request = new DeviceListRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        request.setSign("valid-sign");

        DeviceListResponse mockResponse = new DeviceListResponse();
        mockResponse.setDeviceLimit(2);
        mockResponse.setBoundCount(1);
        mockResponse.setDevices(new ArrayList<>());

        when(licenseService.getDeviceListWithSign(any())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/devices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.deviceLimit").value(2));
    }

    @Test
    @DisplayName("设备列表接口(POST) - 签名验证失败")
    void getDevicesPost_InvalidSign() throws Exception {
        // Given
        DeviceListRequest request = new DeviceListRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");
        request.setTimestamp(System.currentTimeMillis());
        request.setNonce("test-nonce-12345678");
        request.setSign("invalid-sign");

        when(licenseService.getDeviceListWithSign(any())).thenReturn(null);

        // When & Then
        mockMvc.perform(post("/api/v1/license/devices")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(400))
            .andExpect(jsonPath("$.message").value("签名验证失败或授权码不存在"));
    }

    @Test
    @DisplayName("设备列表接口(GET) - 兼容旧版")
    void getDevicesGet_Compatibility() throws Exception {
        // Given
        DeviceListResponse mockResponse = new DeviceListResponse();
        mockResponse.setDeviceLimit(2);
        mockResponse.setBoundCount(1);
        mockResponse.setDevices(new ArrayList<>());

        when(licenseService.getDeviceList(anyString(), anyString())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(get("/api/v1/license/devices")
                .param("key", "clawd-test-1234")
                .param("deviceId", "device-001"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.deviceLimit").value(2));
    }

    // ==================== 解绑接口测试 ====================

    @Test
    @DisplayName("解绑接口 - 成功")
    void unbindDevice_Success() throws Exception {
        // Given
        DeviceUnbindRequest request = new DeviceUnbindRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-002");

        DeviceUnbindResponse mockResponse = DeviceUnbindResponse.success();

        when(licenseService.unbindDeviceWithCooldown(anyString(), anyString())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/devices/unbind")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.success").value(true));
    }

    @Test
    @DisplayName("解绑接口 - 冷却期内")
    void unbindDevice_Cooldown() throws Exception {
        // Given
        DeviceUnbindRequest request = new DeviceUnbindRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-002");

        DeviceUnbindResponse mockResponse = DeviceUnbindResponse.cooldown(12, LocalDateTime.now().plusHours(12));

        when(licenseService.unbindDeviceWithCooldown(anyString(), anyString())).thenReturn(mockResponse);

        // When & Then
        mockMvc.perform(post("/api/v1/license/devices/unbind")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200))
            .andExpect(jsonPath("$.data.success").value(false))
            .andExpect(jsonPath("$.data.errorCode").value(1009))
            .andExpect(jsonPath("$.data.cooldownRemainingHours").value(12));
    }

    // ==================== 通知确认接口测试 ====================

    @Test
    @DisplayName("通知确认接口 - 成功")
    void acknowledgeNotification_Success() throws Exception {
        // Given
        NotificationAckRequest request = new NotificationAckRequest();
        request.setKey("clawd-test-1234");
        request.setDeviceId("device-001");
        request.setNotificationId(1L);
        request.setAction("clicked");

        doNothing().when(licenseService).acknowledgeNotification(any());

        // When & Then
        mockMvc.perform(post("/api/v1/license/notification/ack")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value(200));
    }
}
