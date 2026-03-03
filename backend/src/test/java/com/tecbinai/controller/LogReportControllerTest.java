package com.tecbinai.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.*;
import com.tecbinai.entity.LogReport;
import com.tecbinai.service.LogReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LogReportController 集成测试
 * 覆盖所有 6 个接口 + UA校验 + 管理端鉴权 + 参数校验 + 边界条件
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LogReportControllerTest {

    private static final String UA = "OpenClawCN-Gateway/1.0";
    private static final String ADMIN_TOKEN = "test-token-for-dev-20260222";
    private static final ZoneId CST = ZoneId.of("Asia/Shanghai");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private LogReportService logReportService;

    // ======================== 辅助方法 ========================

    private Map<String, Object> buildValidSubmitRequest() {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("id", "report-" + UUID.randomUUID().toString().substring(0, 8));
        request.put("deviceId", "device-test-001");
        request.put("description", "应用程序在启动时出现崩溃错误");

        Map<String, Object> context = new LinkedHashMap<>();
        context.put("version", "1.2.3");
        context.put("platform", "Windows");
        context.put("hostname", "test-pc");
        context.put("uptime", 3600);
        context.put("timestamp", "2026-02-22T10:00:00+08:00");
        request.put("context", context);

        request.put("logEntries", Arrays.asList(
                "[INFO] Application started",
                "[ERROR] NullPointerException at Main.java:42"
        ));
        request.put("createdAt", "2026-02-22T10:00:00+08:00");
        return request;
    }

    private LogReport buildMockReport(String id, String ticketCode) {
        LogReport report = new LogReport();
        report.setId(id);
        report.setTicketCode(ticketCode);
        report.setDeviceId("device-test-001");
        report.setDescription("应用程序在启动时出现崩溃错误");
        report.setStatus("pending");
        report.setCreatedAt(LocalDateTime.now(CST));
        report.setSubmittedAt(LocalDateTime.now(CST));
        report.setLogEntryCount(2);
        report.setAttachmentCount(0);
        return report;
    }

    // ======================== POST /submit ========================

    @Nested
    @DisplayName("POST /submit - 提交日志报告")
    class SubmitTests {

        @Test
        @DisplayName("正常提交 - 返回 200 + ticketCode")
        void submit_Success() throws Exception {
            // Given
            Map<String, Object> request = buildValidSubmitRequest();
            String reportId = (String) request.get("id");

            LogReport mockReport = buildMockReport(reportId, "AB23CD");
            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);
            when(logReportService.submitReport(any(), anyString(), anyString())).thenReturn(mockReport);

            // When & Then
            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.ticketCode").value("AB23CD"))
                    .andExpect(jsonPath("$.reportId").value(reportId));
        }

        @Test
        @DisplayName("幂等提交 - 相同 ID 返回已有 ticketCode")
        void submit_Idempotent() throws Exception {
            // Given
            Map<String, Object> request = buildValidSubmitRequest();
            String reportId = (String) request.get("id");

            LogReport existing = buildMockReport(reportId, "XY45ZZ");
            when(logReportService.getById(reportId)).thenReturn(existing);

            // When & Then
            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.ticketCode").value("XY45ZZ"));

            // 幂等命中不应调用 submitReport
            verify(logReportService, never()).submitReport(any(), anyString(), anyString());
            // 幂等命中不应检查频率限制
            verify(logReportService, never()).isRateLimited(anyString());
        }

        @Test
        @DisplayName("频率限制 - 返回 429")
        void submit_RateLimited() throws Exception {
            // Given
            Map<String, Object> request = buildValidSubmitRequest();
            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited("device-test-001")).thenReturn(true);
            when(logReportService.getNextRetryTime()).thenReturn("2026-02-23T00:00:00+08:00");

            // When & Then
            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.error").value("RATE_LIMITED"))
                    .andExpect(jsonPath("$.retryAfter").value("2026-02-23T00:00:00+08:00"));
        }

        @Test
        @DisplayName("无 UA - 返回 403")
        void submit_NoUserAgent() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        }

        @Test
        @DisplayName("错误的 UA 前缀 - 返回 403")
        void submit_WrongUserAgent() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", "Mozilla/5.0")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        }

        @Test
        @DisplayName("各种合法 UA 前缀 - Gateway/Desktop/OpsAgent")
        void submit_ValidUserAgentVariants() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            LogReport mockReport = buildMockReport((String) request.get("id"), "AB23CD");
            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);
            when(logReportService.submitReport(any(), anyString(), anyString())).thenReturn(mockReport);

            String[] validUAs = {
                    "OpenClawCN-Gateway/1.0",
                    "OpenClawCN-Desktop/2.1",
                    "OpenClawCN-OpsAgent/0.5"
            };

            for (String ua : validUAs) {
                mockMvc.perform(post("/api/v1/log-report/submit")
                                .header("User-Agent", ua)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                        .andExpect(status().isOk());
            }
        }

        @Test
        @DisplayName("缺少必填字段 description - 返回 400")
        void submit_MissingDescription() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.remove("description");

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false))
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("description 太短 - 返回 400")
        void submit_DescriptionTooShort() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.put("description", "ab");

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("缺少 logEntries - 返回 400")
        void submit_MissingLogEntries() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.remove("logEntries");

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("空 logEntries 列表 - 返回 400")
        void submit_EmptyLogEntries() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.put("logEntries", Collections.emptyList());

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("缺少 context - 返回 400")
        void submit_MissingContext() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.remove("context");

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("context 缺少 version - 返回 400")
        void submit_ContextMissingVersion() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("platform", "Windows");
            context.put("timestamp", "2026-02-22T10:00:00+08:00");
            request.put("context", context);

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("无效的 createdAt 时间格式 - 返回 400")
        void submit_InvalidCreatedAtFormat() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.put("createdAt", "not-a-date");

            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.message").value("创建时间格式无效"));
        }

        @Test
        @DisplayName("无效的附件格式 - 返回 400")
        void submit_InvalidAttachmentFormat() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.put("attachments", Arrays.asList("not-a-data-url"));

            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.message").value("图片格式无效"));
        }

        @Test
        @DisplayName("超过 4 张附件 - 返回 400")
        void submit_TooManyAttachments() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            request.put("attachments", Arrays.asList(
                    "data:image/png;base64,AA==",
                    "data:image/png;base64,AA==",
                    "data:image/png;base64,AA==",
                    "data:image/png;base64,AA=="
            ));

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("context.platform 为空也能提交（可选字段）")
        void submit_NoPlatformInContext() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            Map<String, Object> context = new LinkedHashMap<>();
            context.put("version", "1.2.3");
            context.put("timestamp", "2026-02-22T10:00:00+08:00");
            // 不传 platform
            request.put("context", context);

            LogReport mockReport = buildMockReport((String) request.get("id"), "AB23CD");
            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);
            when(logReportService.submitReport(any(), anyString(), anyString())).thenReturn(mockReport);

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("Service 内部异常 - 返回 500")
        void submit_InternalError() throws Exception {
            Map<String, Object> request = buildValidSubmitRequest();
            when(logReportService.getById(anyString())).thenReturn(null);
            when(logReportService.isRateLimited(anyString())).thenReturn(false);
            when(logReportService.submitReport(any(), anyString(), anyString()))
                    .thenThrow(new RuntimeException("Disk full"));

            mockMvc.perform(post("/api/v1/log-report/submit")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"));
        }
    }

    // ======================== GET /status ========================

    @Nested
    @DisplayName("GET /status - 查询工单状态")
    class StatusTests {

        @Test
        @DisplayName("正常查询 pending 工单")
        void status_PendingReport() throws Exception {
            // Given
            LogReport report = buildMockReport("rpt-001", "AB23CD");
            report.setStatus("pending");
            when(logReportService.getByTicketCode("AB23CD")).thenReturn(report);

            // When & Then
            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "AB23CD"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.report.ticketCode").value("AB23CD"))
                    .andExpect(jsonPath("$.report.status").value("pending"))
                    .andExpect(jsonPath("$.report.reply").doesNotExist());
        }

        @Test
        @DisplayName("查询已回复工单 - 包含 reply 信息")
        void status_RepliedReport() throws Exception {
            // Given
            LogReport report = buildMockReport("rpt-002", "XY45ZZ");
            report.setStatus("replied");
            report.setReplyContent("已处理，请更新到最新版本");
            report.setRepliedAt(LocalDateTime.of(2026, 2, 22, 14, 30, 0));
            when(logReportService.getByTicketCode("XY45ZZ")).thenReturn(report);

            // When & Then
            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "XY45ZZ"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.report.status").value("replied"))
                    .andExpect(jsonPath("$.report.reply.content").value("已处理，请更新到最新版本"))
                    .andExpect(jsonPath("$.report.reply.repliedAt").exists());
        }

        @Test
        @DisplayName("工单码不存在 - 返回 404")
        void status_NotFound() throws Exception {
            when(logReportService.getByTicketCode("ZZZZZZ")).thenReturn(null);

            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "ZZZZZZ"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        }

        @Test
        @DisplayName("工单码格式无效 - 太短")
        void status_InvalidTicketCode_TooShort() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "AB"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("工单码包含非法字符（0, O, 1, I, L）")
        void status_InvalidTicketCode_ForbiddenChars() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "AB00OO"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("工单码小写自动转大写")
        void status_LowercaseTicketCode() throws Exception {
            LogReport report = buildMockReport("rpt-003", "AB23CD");
            when(logReportService.getByTicketCode("AB23CD")).thenReturn(report);

            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", "ab23cd"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }

        @Test
        @DisplayName("空工单码 - 返回 400")
        void status_EmptyTicketCode() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/status")
                            .header("User-Agent", UA)
                            .param("ticketCode", ""))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("无 UA 请求 - 返回 403")
        void status_NoUserAgent() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/status")
                            .param("ticketCode", "AB23CD"))
                    .andExpect(status().isForbidden());
        }
    }

    // ======================== GET /health ========================

    @Nested
    @DisplayName("GET /health - 健康检查")
    class HealthTests {

        @Test
        @DisplayName("数据库正常 - 返回 ok")
        void health_Ok() throws Exception {
            when(logReportService.checkDatabase()).thenReturn(true);

            mockMvc.perform(get("/api/v1/log-report/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ok"))
                    .andExpect(jsonPath("$.timestamp").exists());
        }

        @Test
        @DisplayName("数据库异常 - 返回 503")
        void health_DbDown() throws Exception {
            when(logReportService.checkDatabase()).thenReturn(false);

            mockMvc.perform(get("/api/v1/log-report/health"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value("error"))
                    .andExpect(jsonPath("$.message").value("Database connection failed"));
        }

        @Test
        @DisplayName("不需要 UA 也能访问")
        void health_NoUserAgentRequired() throws Exception {
            when(logReportService.checkDatabase()).thenReturn(true);

            // 不设置 User-Agent
            mockMvc.perform(get("/api/v1/log-report/health"))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Service 异常 - 返回 503")
        void health_ServiceException() throws Exception {
            when(logReportService.checkDatabase()).thenThrow(new RuntimeException("Connection refused"));

            mockMvc.perform(get("/api/v1/log-report/health"))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.status").value("error"));
        }
    }

    // ======================== GET /admin/list ========================

    @Nested
    @DisplayName("GET /admin/list - 管理端报告列表")
    class AdminListTests {

        @Test
        @DisplayName("正常查询列表")
        void adminList_Success() throws Exception {
            // Given
            List<LogReportAdminListItem> items = new ArrayList<>();
            items.add(LogReportAdminListItem.builder()
                    .id("rpt-001").ticketCode("AB23CD").deviceId("dev-001")
                    .description("崩溃").status("pending").logEntryCount(5)
                    .createdAt("2026-02-22T10:00:00+08:00").build());
            when(logReportService.adminList(isNull(), isNull(), eq(20))).thenReturn(items);
            when(logReportService.adminCount(isNull(), isNull())).thenReturn(1L);

            // When & Then
            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.reports").isArray())
                    .andExpect(jsonPath("$.reports[0].ticketCode").value("AB23CD"))
                    .andExpect(jsonPath("$.total").value(1));
        }

        @Test
        @DisplayName("按 status 筛选")
        void adminList_FilterByStatus() throws Exception {
            when(logReportService.adminList(eq("pending"), isNull(), eq(20))).thenReturn(new ArrayList<>());
            when(logReportService.adminCount(eq("pending"), isNull())).thenReturn(0L);

            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .param("status", "pending"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));

            verify(logReportService).adminList("pending", null, 20);
        }

        @Test
        @DisplayName("按 deviceId 筛选")
        void adminList_FilterByDeviceId() throws Exception {
            when(logReportService.adminList(isNull(), eq("dev-001"), eq(20))).thenReturn(new ArrayList<>());
            when(logReportService.adminCount(isNull(), eq("dev-001"))).thenReturn(0L);

            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .param("deviceId", "dev-001"))
                    .andExpect(status().isOk());

            verify(logReportService).adminList(null, "dev-001", 20);
        }

        @Test
        @DisplayName("自定义 limit 参数")
        void adminList_CustomLimit() throws Exception {
            when(logReportService.adminList(isNull(), isNull(), eq(50))).thenReturn(new ArrayList<>());
            when(logReportService.adminCount(isNull(), isNull())).thenReturn(0L);

            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .param("limit", "50"))
                    .andExpect(status().isOk());

            verify(logReportService).adminList(null, null, 50);
        }

        @Test
        @DisplayName("limit 超过 100 被截断到 100")
        void adminList_LimitClamped() throws Exception {
            when(logReportService.adminList(isNull(), isNull(), eq(100))).thenReturn(new ArrayList<>());
            when(logReportService.adminCount(isNull(), isNull())).thenReturn(0L);

            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .param("limit", "999"))
                    .andExpect(status().isOk());

            verify(logReportService).adminList(null, null, 100);
        }

        @Test
        @DisplayName("limit < 1 被重置为 20")
        void adminList_LimitTooSmall() throws Exception {
            when(logReportService.adminList(isNull(), isNull(), eq(20))).thenReturn(new ArrayList<>());
            when(logReportService.adminCount(isNull(), isNull())).thenReturn(0L);

            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .param("limit", "0"))
                    .andExpect(status().isOk());

            verify(logReportService).adminList(null, null, 20);
        }

        @Test
        @DisplayName("无 Token - 返回 401")
        void adminList_NoToken() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
        }

        @Test
        @DisplayName("错误 Token - 返回 401")
        void adminList_WrongToken() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer wrong-token"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
        }

        @Test
        @DisplayName("无 UA + 有 Token - 返回 403")
        void adminList_NoUA() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("FORBIDDEN"));
        }

        @Test
        @DisplayName("非 Bearer 格式 Token - 返回 401")
        void adminList_NonBearerFormat() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/list")
                            .header("User-Agent", UA)
                            .header("Authorization", "Basic " + ADMIN_TOKEN))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ======================== GET /admin/detail/:ticketCode ========================

    @Nested
    @DisplayName("GET /admin/detail/:ticketCode - 管理端报告详情")
    class AdminDetailTests {

        @Test
        @DisplayName("正常查询详情 - pending 报告")
        void adminDetail_Success() throws Exception {
            // Given
            LogReportAdminDetailDto detail = LogReportAdminDetailDto.builder()
                    .id("rpt-001")
                    .ticketCode("AB23CD")
                    .deviceId("dev-001")
                    .description("崩溃错误")
                    .status("pending")
                    .context(new LogReportContext())
                    .logEntries(Arrays.asList("[INFO] line1", "[ERROR] line2"))
                    .createdAt("2026-02-22T10:00:00+08:00")
                    .build();

            when(logReportService.adminDetail("AB23CD")).thenReturn(detail);

            // When & Then
            mockMvc.perform(get("/api/v1/log-report/admin/detail/AB23CD")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.report.id").value("rpt-001"))
                    .andExpect(jsonPath("$.report.logEntries").isArray())
                    .andExpect(jsonPath("$.report.logEntries[1]").value("[ERROR] line2"));
        }

        @Test
        @DisplayName("带回复的详情")
        void adminDetail_WithReply() throws Exception {
            LogReportAdminDetailDto detail = LogReportAdminDetailDto.builder()
                    .id("rpt-002")
                    .ticketCode("XY45ZZ")
                    .status("replied")
                    .reply(LogReportAdminDetailDto.LogReportAdminReplyDto.builder()
                            .content("已修复")
                            .repliedAt("2026-02-22T14:00:00+08:00")
                            .build())
                    .logEntries(Collections.emptyList())
                    .createdAt("2026-02-22T10:00:00+08:00")
                    .build();

            when(logReportService.adminDetail("XY45ZZ")).thenReturn(detail);

            mockMvc.perform(get("/api/v1/log-report/admin/detail/XY45ZZ")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.report.reply.content").value("已修复"));
        }

        @Test
        @DisplayName("工单不存在 - 返回 404")
        void adminDetail_NotFound() throws Exception {
            when(logReportService.adminDetail("ZZZZZZ")).thenReturn(null);

            mockMvc.perform(get("/api/v1/log-report/admin/detail/ZZZZZZ")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        }

        @Test
        @DisplayName("工单码格式无效 - 返回 400")
        void adminDetail_InvalidTicketCode() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/detail/INVALID!!")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("无鉴权 - 返回 401")
        void adminDetail_NoAuth() throws Exception {
            mockMvc.perform(get("/api/v1/log-report/admin/detail/AB23CD")
                            .header("User-Agent", UA))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ======================== POST /admin/reply ========================

    @Nested
    @DisplayName("POST /admin/reply - 管理端回复工单")
    class AdminReplyTests {

        @Test
        @DisplayName("正常回复 - 默认 replied 状态")
        void adminReply_Success_DefaultStatus() throws Exception {
            // Given
            LogReport report = buildMockReport("rpt-001", "AB23CD");
            report.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
            when(logReportService.getByTicketCode("AB23CD")).thenReturn(report);
            doAnswer(invocation -> {
                LogReport r = invocation.getArgument(0);
                r.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
                r.setStatus("replied");
                return null;
            }).when(logReportService).replyReport(any(), eq("已修复，请重试"), eq("replied"));

            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "AB23CD");
            request.put("content", "已修复，请重试");

            // When & Then
            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.ticketCode").value("AB23CD"))
                    .andExpect(jsonPath("$.data.status").value("replied"));
        }

        @Test
        @DisplayName("回复并关闭 - closed 状态")
        void adminReply_ClosedStatus() throws Exception {
            LogReport report = buildMockReport("rpt-002", "XY45ZZ");
            report.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
            when(logReportService.getByTicketCode("XY45ZZ")).thenReturn(report);
            doAnswer(invocation -> {
                LogReport r = invocation.getArgument(0);
                r.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
                r.setStatus("closed");
                return null;
            }).when(logReportService).replyReport(any(), anyString(), eq("closed"));

            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "XY45ZZ");
            request.put("content", "问题已解决");
            request.put("status", "closed");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("closed"));
        }

        @Test
        @DisplayName("非法状态参数被忽略，默认 replied")
        void adminReply_InvalidStatusDefaultsToReplied() throws Exception {
            LogReport report = buildMockReport("rpt-003", "MM22NN");
            report.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
            when(logReportService.getByTicketCode("MM22NN")).thenReturn(report);
            doAnswer(invocation -> {
                LogReport r = invocation.getArgument(0);
                r.setRepliedAt(LocalDateTime.of(2026, 2, 22, 15, 0, 0));
                r.setStatus("replied");
                return null;
            }).when(logReportService).replyReport(any(), anyString(), eq("replied"));

            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "MM22NN");
            request.put("content", "测试");
            request.put("status", "invalid_status");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("replied"));

            // 确认 Service 被调用时状态是 replied（非法值被过滤为默认）
            verify(logReportService).replyReport(any(), anyString(), eq("replied"));
        }

        @Test
        @DisplayName("工单不存在 - 返回 404")
        void adminReply_TicketNotFound() throws Exception {
            when(logReportService.getByTicketCode("ZZZZZZ")).thenReturn(null);

            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "ZZZZZZ");
            request.put("content", "回复内容");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("NOT_FOUND"));
        }

        @Test
        @DisplayName("回复内容为空 - 返回 400")
        void adminReply_EmptyContent() throws Exception {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "AB23CD");
            request.put("content", "");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("缺少工单号 - 返回 400")
        void adminReply_MissingTicketCode() throws Exception {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("content", "回复内容");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .header("Authorization", "Bearer " + ADMIN_TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        }

        @Test
        @DisplayName("无鉴权 - 返回 401")
        void adminReply_NoAuth() throws Exception {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("ticketCode", "AB23CD");
            request.put("content", "回复内容");

            mockMvc.perform(post("/api/v1/log-report/admin/reply")
                            .header("User-Agent", UA)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isUnauthorized());
        }
    }
}
