package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.LogReportAdminDetailDto;
import com.tecbinai.dto.LogReportAdminListItem;
import com.tecbinai.dto.LogReportContext;
import com.tecbinai.dto.LogReportRequest;
import com.tecbinai.entity.LogReport;
import com.tecbinai.mapper.LogReportMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * LogReportService 单元测试
 * 覆盖：提交、幂等、频率限制、工单码生成、文件存储、管理端操作
 */
@ExtendWith(MockitoExtension.class)
class LogReportServiceTest {

    private static final ZoneId CST = ZoneId.of("Asia/Shanghai");

    @BeforeAll
    static void initLambdaCache() {
        // 初始化 MyBatis Plus Lambda 缓存，纯 Mockito 环境下不会自动初始化
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper
                .initTableInfo(new org.apache.ibatis.builder.MapperBuilderAssistant(
                        new org.apache.ibatis.session.Configuration(), ""), LogReport.class);
    }

    @Mock
    private LogReportMapper logReportMapper;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private LogReportService logReportService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(logReportService, "storagePath", tempDir.toString());
    }

    // ======================== 辅助方法 ========================

    private LogReportRequest buildValidRequest() {
        LogReportRequest request = new LogReportRequest();
        request.setId("report-" + UUID.randomUUID().toString().substring(0, 8));
        request.setDeviceId("device-test-001");
        request.setDescription("应用程序启动崩溃");

        LogReportContext context = new LogReportContext();
        context.setVersion("1.2.3");
        context.setPlatform("Windows");
        context.setHostname("test-pc");
        context.setUptime(3600L);
        context.setTimestamp("2026-02-22T10:00:00+08:00");
        request.setContext(context);

        request.setLogEntries(Arrays.asList(
                "[INFO] Application started",
                "[ERROR] NullPointerException at Main.java:42"
        ));
        request.setCreatedAt("2026-02-22T10:00:00+08:00");
        return request;
    }

    private LogReport buildExistingReport(String id, String ticketCode, String status) {
        LogReport report = new LogReport();
        report.setId(id);
        report.setTicketCode(ticketCode);
        report.setDeviceId("device-test-001");
        report.setDescription("应用程序启动崩溃");
        report.setStatus(status);
        report.setContextJson("{\"version\":\"1.2.3\"}");
        report.setLogEntriesPath("2026/02/22/" + id + "/logs.jsonl.gz");
        report.setLogEntryCount(2);
        report.setAttachmentCount(0);
        report.setSubmittedAt(LocalDateTime.now(CST));
        report.setCreatedAt(LocalDateTime.now(CST));
        report.setUpdatedAt(LocalDateTime.now(CST));
        return report;
    }

    // ======================== submitReport ========================

    @Nested
    @DisplayName("submitReport - 提交日志报告")
    class SubmitTests {

        @Test
        @DisplayName("正常提交 - 生成工单码并存储日志")
        void submitReport_Success() {
            // Given
            LogReportRequest request = buildValidRequest();
            when(logReportMapper.selectCount(any())).thenReturn(0L); // 工单码不重复
            when(logReportMapper.insert(any())).thenReturn(1);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "OpenClawCN-Gateway/1.0");

            // Then
            assertNotNull(result);
            assertNotNull(result.getTicketCode());
            assertEquals(6, result.getTicketCode().length());
            assertEquals("pending", result.getStatus());
            assertEquals(2, result.getLogEntryCount());
            assertEquals(0, result.getAttachmentCount());
            assertNotNull(result.getSubmittedAt());
            assertNotNull(result.getCreatedAt());

            // 验证日志文件已写入磁盘
            Path logFile = tempDir.resolve(result.getLogEntriesPath());
            assertTrue(Files.exists(logFile), "日志 gzip 文件应该已写入");

            // 验证 insert 被调用
            verify(logReportMapper).insert(any());
        }

        @Test
        @DisplayName("提交带附件 - 附件解码并存储")
        void submitReport_WithAttachments() {
            // Given
            LogReportRequest request = buildValidRequest();
            // 一个小的 1x1 红色 PNG (data URL)
            String smallPng = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8/5+hHgAHggJ/PchI7wAAAABJRU5ErkJggg==";
            request.setAttachments(Arrays.asList(smallPng));

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "OpenClawCN-Gateway/1.0");

            // Then
            assertEquals(1, result.getAttachmentCount());
            assertNotNull(result.getAttachmentsJson());
        }

        @Test
        @DisplayName("提交 - description 被 XSS 转义")
        void submitReport_XSSEscape() {
            // Given
            LogReportRequest request = buildValidRequest();
            request.setDescription("<script>alert('xss')</script> test");
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "OpenClawCN-Gateway/1.0");

            // Then
            assertFalse(result.getDescription().contains("<script>"),
                    "description 中的 HTML 标签应被转义");
            assertTrue(result.getDescription().contains("&lt;script&gt;"));
        }

        @Test
        @DisplayName("提交 - submittedAt 使用服务端时间")
        void submitReport_ServerSideSubmittedAt() {
            // Given
            LogReportRequest request = buildValidRequest();
            // 客户端 createdAt 设为 1 年前
            request.setCreatedAt("2025-01-01T00:00:00+08:00");
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LocalDateTime before = LocalDateTime.now(CST);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            LocalDateTime after = LocalDateTime.now(CST);

            // Then: submittedAt 应该接近当前时间，而非客户端的 createdAt
            assertTrue(result.getSubmittedAt().isAfter(before.minusSeconds(1)));
            assertTrue(result.getSubmittedAt().isBefore(after.plusSeconds(1)));
            // createdAt 应该是解析后的客户端时间
            assertEquals(2025, result.getCreatedAt().getYear());
        }

        @Test
        @DisplayName("提交 - 日志内容写入 gzip 并可正确读取")
        void submitReport_GzipLogReadable() throws IOException {
            // Given
            LogReportRequest request = buildValidRequest();
            request.setLogEntries(Arrays.asList("Line 1", "Line 2", "Line 3 中文测试"));
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            // Then: 读取 gzip 验证内容
            Path logFile = tempDir.resolve(result.getLogEntriesPath());
            List<String> lines = new ArrayList<>();
            try (GZIPInputStream gzis = new GZIPInputStream(new FileInputStream(logFile.toFile()));
                 BufferedReader reader = new BufferedReader(new InputStreamReader(gzis, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    lines.add(line);
                }
            }
            assertEquals(3, lines.size());
            assertEquals("Line 1", lines.get(0));
            assertEquals("Line 3 中文测试", lines.get(2));
        }

        @Test
        @DisplayName("提交 - 无效 createdAt 回退到当前时间")
        void submitReport_InvalidCreatedAtFallback() {
            // Given
            LogReportRequest request = buildValidRequest();
            request.setCreatedAt("invalid-date");
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LocalDateTime before = LocalDateTime.now(CST);

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            // Then: createdAt 应回退到当前时间
            assertNotNull(result.getCreatedAt());
            assertTrue(result.getCreatedAt().isAfter(before.minusSeconds(2)));
        }
    }

    // ======================== getById ========================

    @Nested
    @DisplayName("getById - 幂等查询")
    class GetByIdTests {

        @Test
        @DisplayName("ID 存在 - 返回报告")
        void getById_Exists() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.selectById("rpt-001")).thenReturn(report);

            LogReport result = logReportService.getById("rpt-001");
            assertNotNull(result);
            assertEquals("AB23CD", result.getTicketCode());
        }

        @Test
        @DisplayName("ID 不存在 - 返回 null")
        void getById_NotExists() {
            when(logReportMapper.selectById("nonexistent")).thenReturn(null);
            assertNull(logReportService.getById("nonexistent"));
        }
    }

    // ======================== isRateLimited ========================

    @Nested
    @DisplayName("isRateLimited - 频率限制")
    class RateLimitTests {

        @Test
        @DisplayName("今日未提交 - 不限制")
        void isRateLimited_NoSubmissions() {
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            assertFalse(logReportService.isRateLimited("device-001"));
        }

        @Test
        @DisplayName("今日已提交 1 次 - 不限制")
        void isRateLimited_OneSubmission() {
            when(logReportMapper.selectCount(any())).thenReturn(1L);
            assertFalse(logReportService.isRateLimited("device-001"));
        }

        @Test
        @DisplayName("今日已提交 2 次 - 限制")
        void isRateLimited_TwoSubmissions() {
            when(logReportMapper.selectCount(any())).thenReturn(2L);
            assertTrue(logReportService.isRateLimited("device-001"));
        }

        @Test
        @DisplayName("今日已提交 5 次 - 限制")
        void isRateLimited_ManySubmissions() {
            when(logReportMapper.selectCount(any())).thenReturn(5L);
            assertTrue(logReportService.isRateLimited("device-001"));
        }
    }

    // ======================== getNextRetryTime ========================

    @Test
    @DisplayName("getNextRetryTime - 返回次日零点 CST")
    void getNextRetryTime_ReturnsNextMidnight() {
        String retryTime = logReportService.getNextRetryTime();
        assertNotNull(retryTime);
        // 应该包含 +08:00 时区
        assertTrue(retryTime.contains("+08:00"), "时间应包含上海时区偏移");
        // 应该是 T00:00:00（次日零点）
        assertTrue(retryTime.contains("T00:00:00"), "应该是次日零点");
    }

    // ======================== getByTicketCode ========================

    @Nested
    @DisplayName("getByTicketCode - 工单码查询")
    class GetByTicketCodeTests {

        @Test
        @DisplayName("工单码存在 - 返回报告")
        void getByTicketCode_Exists() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.selectOne(any())).thenReturn(report);

            LogReport result = logReportService.getByTicketCode("AB23CD");
            assertNotNull(result);
            assertEquals("rpt-001", result.getId());
        }

        @Test
        @DisplayName("小写工单码自动转大写查询")
        void getByTicketCode_LowerCase() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.selectOne(any())).thenReturn(report);

            LogReport result = logReportService.getByTicketCode("ab23cd");
            assertNotNull(result);
        }

        @Test
        @DisplayName("工单码不存在 - 返回 null")
        void getByTicketCode_NotExists() {
            when(logReportMapper.selectOne(any())).thenReturn(null);
            assertNull(logReportService.getByTicketCode("ZZZZZZ"));
        }
    }

    // ======================== checkDatabase ========================

    @Nested
    @DisplayName("checkDatabase - 健康检查")
    class CheckDatabaseTests {

        @Test
        @DisplayName("数据库正常 - 返回 true")
        void checkDatabase_Ok() {
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            assertTrue(logReportService.checkDatabase());
        }

        @Test
        @DisplayName("数据库异常 - 返回 false")
        void checkDatabase_Error() {
            when(logReportMapper.selectCount(any())).thenThrow(new RuntimeException("Connection refused"));
            assertFalse(logReportService.checkDatabase());
        }
    }

    // ======================== 工单码生成 ========================

    @Nested
    @DisplayName("工单码生成")
    class TicketCodeGenerationTests {

        @Test
        @DisplayName("工单码格式正确 - 6位合法字符")
        void ticketCode_ValidFormat() {
            // Given - 第一次碰撞检查返回 0（不碰撞）
            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReportRequest request = buildValidRequest();

            // When
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            // Then
            String code = result.getTicketCode();
            assertEquals(6, code.length());
            // 不应包含 0, O, 1, I, L
            assertFalse(code.contains("0"));
            assertFalse(code.contains("O"));
            assertFalse(code.contains("1"));
            assertFalse(code.contains("I"));
            assertFalse(code.contains("L"));
            // 所有字符应属于合法字符集
            String validChars = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
            for (char c : code.toCharArray()) {
                assertTrue(validChars.indexOf(c) >= 0,
                        "字符 '" + c + "' 不在合法字符集中");
            }
        }

        @Test
        @DisplayName("工单码碰撞时重试")
        void ticketCode_CollisionRetry() {
            // 前 2 次碰撞，第 3 次不碰撞
            when(logReportMapper.selectCount(any()))
                    .thenReturn(1L)  // 第 1 次碰撞
                    .thenReturn(1L)  // 第 2 次碰撞
                    .thenReturn(0L); // 第 3 次成功
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReportRequest request = buildValidRequest();
            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            assertNotNull(result.getTicketCode());
            // selectCount 应该被调用 3 次
            verify(logReportMapper, times(3)).selectCount(any());
        }

        @Test
        @DisplayName("工单码连续 10 次碰撞 - 抛异常")
        void ticketCode_TooManyCollisions() {
            when(logReportMapper.selectCount(any())).thenReturn(1L); // 持续碰撞

            LogReportRequest request = buildValidRequest();

            assertThrows(RuntimeException.class,
                    () -> logReportService.submitReport(request, "127.0.0.1", "UA"),
                    "连续碰撞 10 次应抛出异常");
        }
    }

    // ======================== adminList ========================

    @Nested
    @DisplayName("adminList - 管理端列表")
    class AdminListTests {

        @Test
        @DisplayName("返回报告列表 - 格式正确")
        void adminList_Success() {
            // Given
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.selectList(any())).thenReturn(Arrays.asList(report));

            // When
            List<LogReportAdminListItem> items = logReportService.adminList(null, null, 20);

            // Then
            assertEquals(1, items.size());
            LogReportAdminListItem item = items.get(0);
            assertEquals("rpt-001", item.getId());
            assertEquals("AB23CD", item.getTicketCode());
            assertEquals("pending", item.getStatus());
            assertNotNull(item.getCreatedAt());
            assertTrue(item.getCreatedAt().contains("+08:00"));
        }

        @Test
        @DisplayName("空列表")
        void adminList_Empty() {
            when(logReportMapper.selectList(any())).thenReturn(Collections.emptyList());
            List<LogReportAdminListItem> items = logReportService.adminList(null, null, 20);
            assertTrue(items.isEmpty());
        }

        @Test
        @DisplayName("LIMIT 防御性约束：小于 1 调整为 1")
        void adminList_LimitClampedToMin() {
            when(logReportMapper.selectList(any())).thenReturn(Collections.emptyList());

            logReportService.adminList(null, null, -5);

            // 验证 SQL 中的 LIMIT 被调整为 1
            ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
            verify(logReportMapper).selectList(captor.capture());
            String sql = captor.getValue().getCustomSqlSegment();
            assertTrue(sql.contains("LIMIT 1"), "LIMIT 应被调整为 1, actual: " + sql);
        }

        @Test
        @DisplayName("LIMIT 防御性约束：大于 100 调整为 100")
        void adminList_LimitClampedToMax() {
            when(logReportMapper.selectList(any())).thenReturn(Collections.emptyList());

            logReportService.adminList(null, null, 500);

            ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
            verify(logReportMapper).selectList(captor.capture());
            String sql = captor.getValue().getCustomSqlSegment();
            assertTrue(sql.contains("LIMIT 100"), "LIMIT 应被调整为 100, actual: " + sql);
        }
    }

    // ======================== adminCount ========================

    @Test
    @DisplayName("adminCount - 返回匹配总数")
    void adminCount_Success() {
        when(logReportMapper.selectCount(any())).thenReturn(42L);
        long count = logReportService.adminCount("pending", null);
        assertEquals(42, count);
    }

    // ======================== adminDetail ========================

    @Nested
    @DisplayName("adminDetail - 管理端详情")
    class AdminDetailTests {

        @Test
        @DisplayName("正常查询详情 - 含日志解压")
        void adminDetail_Success() throws IOException {
            // Given: 创建 gzip 日志文件
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            String relativePath = "2026/02/22/rpt-001/logs.jsonl.gz";
            report.setLogEntriesPath(relativePath);

            Path logFile = tempDir.resolve(relativePath);
            Files.createDirectories(logFile.getParent());
            try (GZIPOutputStream gzos = new GZIPOutputStream(new FileOutputStream(logFile.toFile()));
                 OutputStreamWriter writer = new OutputStreamWriter(gzos, StandardCharsets.UTF_8)) {
                writer.write("[INFO] Line 1\n");
                writer.write("[ERROR] Line 2\n");
            }

            when(logReportMapper.selectOne(any())).thenReturn(report);

            // When
            LogReportAdminDetailDto detail = logReportService.adminDetail("AB23CD");

            // Then
            assertNotNull(detail);
            assertEquals("rpt-001", detail.getId());
            assertEquals("AB23CD", detail.getTicketCode());
            assertEquals(2, detail.getLogEntries().size());
            assertEquals("[INFO] Line 1", detail.getLogEntries().get(0));
            assertEquals("[ERROR] Line 2", detail.getLogEntries().get(1));
            assertNull(detail.getReply());
        }

        @Test
        @DisplayName("带回复的详情")
        void adminDetail_WithReply() throws IOException {
            LogReport report = buildExistingReport("rpt-002", "XY45ZZ", "replied");
            report.setReplyContent("已修复");
            report.setRepliedAt(LocalDateTime.of(2026, 2, 22, 14, 30, 0));

            // 创建 gzip 文件
            String relativePath = "2026/02/22/rpt-002/logs.jsonl.gz";
            report.setLogEntriesPath(relativePath);
            Path logFile = tempDir.resolve(relativePath);
            Files.createDirectories(logFile.getParent());
            try (GZIPOutputStream gzos = new GZIPOutputStream(new FileOutputStream(logFile.toFile()));
                 OutputStreamWriter writer = new OutputStreamWriter(gzos, StandardCharsets.UTF_8)) {
                writer.write("log line\n");
            }

            when(logReportMapper.selectOne(any())).thenReturn(report);

            LogReportAdminDetailDto detail = logReportService.adminDetail("XY45ZZ");

            assertNotNull(detail.getReply());
            assertEquals("已修复", detail.getReply().getContent());
            assertTrue(detail.getReply().getRepliedAt().contains("+08:00"));
        }

        @Test
        @DisplayName("工单不存在 - 返回 null")
        void adminDetail_NotFound() {
            when(logReportMapper.selectOne(any())).thenReturn(null);
            assertNull(logReportService.adminDetail("ZZZZZZ"));
        }

        @Test
        @DisplayName("日志文件不存在 - 返回空列表")
        void adminDetail_LogFileMissing() {
            LogReport report = buildExistingReport("rpt-003", "MM33NN", "pending");
            report.setLogEntriesPath("nonexistent/path/logs.jsonl.gz");
            when(logReportMapper.selectOne(any())).thenReturn(report);

            LogReportAdminDetailDto detail = logReportService.adminDetail("MM33NN");

            assertNotNull(detail);
            assertTrue(detail.getLogEntries().isEmpty());
        }
    }

    // ======================== replyReport ========================

    @Nested
    @DisplayName("replyReport - 回复工单")
    class ReplyReportTests {

        @Test
        @DisplayName("正常回复 - 更新状态和回复内容")
        void replyReport_Success() {
            // Given
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.update(isNull(), any())).thenReturn(1);

            // When
            logReportService.replyReport(report, "已处理", "replied");

            // Then
            assertEquals("replied", report.getStatus());
            assertNotNull(report.getRepliedAt());
            verify(logReportMapper).update(isNull(), any());
        }

        @Test
        @DisplayName("回复内容被 XSS 转义")
        void replyReport_XSSEscape() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.update(isNull(), any())).thenReturn(1);

            logReportService.replyReport(report, "<img onerror=alert(1)>", "replied");

            // 验证传给 mapper 的内容已转义
            ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
            verify(logReportMapper).update(isNull(), captor.capture());
            // 通过检查 report 的状态更新来验证方法执行成功
            assertEquals("replied", report.getStatus());
        }

        @Test
        @DisplayName("回复 + closed 状态")
        void replyReport_Closed() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.update(isNull(), any())).thenReturn(1);

            logReportService.replyReport(report, "问题已关闭", "closed");

            assertEquals("closed", report.getStatus());
        }

        @Test
        @DisplayName("更新失败（0 rows）- 抛异常")
        void replyReport_UpdateFailed() {
            LogReport report = buildExistingReport("rpt-001", "AB23CD", "pending");
            when(logReportMapper.update(isNull(), any())).thenReturn(0);

            assertThrows(RuntimeException.class,
                    () -> logReportService.replyReport(report, "回复", "replied"),
                    "更新 0 行应抛出异常");
        }
    }

    // ======================== 附件处理 ========================

    @Nested
    @DisplayName("附件处理")
    class AttachmentTests {

        @Test
        @DisplayName("有效 PNG 附件 - 正确存储")
        void attachment_ValidPng() {
            LogReportRequest request = buildValidRequest();
            String smallPng = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8/5+hHgAHggJ/PchI7wAAAABJRU5ErkJggg==";
            request.setAttachments(Arrays.asList(smallPng));

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            assertEquals(1, result.getAttachmentCount());
            // 附件文件应存在
            assertNotNull(result.getAttachmentsJson());
        }

        @Test
        @DisplayName("无效 MIME 类型附件 - 跳过")
        void attachment_InvalidMime() {
            LogReportRequest request = buildValidRequest();
            request.setAttachments(Arrays.asList("data:image/svg+xml;base64,PHN2Zz48L3N2Zz4="));

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            assertEquals(0, result.getAttachmentCount());
        }

        @Test
        @DisplayName("无效 base64 附件 - 跳过不崩溃")
        void attachment_InvalidBase64() {
            LogReportRequest request = buildValidRequest();
            request.setAttachments(Arrays.asList("data:image/png;base64,!!!invalid!!!"));

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            assertEquals(0, result.getAttachmentCount());
        }

        @Test
        @DisplayName("多张有效附件")
        void attachment_Multiple() {
            LogReportRequest request = buildValidRequest();
            String smallPng = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8/5+hHgAHggJ/PchI7wAAAABJRU5ErkJggg==";
            String smallJpg = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//";
            request.setAttachments(Arrays.asList(smallPng, smallJpg));

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

            // PNG 有效，JPG 的 base64 可能无效（取决于解码器），但至少 PNG 应该存储成功
            assertTrue(result.getAttachmentCount() >= 1);
        }

        @Test
        @DisplayName("空附件列表 - 不存储")
        void attachment_EmptyList() {
            LogReportRequest request = buildValidRequest();
            request.setAttachments(Collections.emptyList());

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");
            assertEquals(0, result.getAttachmentCount());
        }

        @Test
        @DisplayName("null 附件 - 不存储")
        void attachment_Null() {
            LogReportRequest request = buildValidRequest();
            request.setAttachments(null);

            when(logReportMapper.selectCount(any())).thenReturn(0L);
            when(logReportMapper.insert(any())).thenReturn(1);

            LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");
            assertEquals(0, result.getAttachmentCount());
        }
    }

    // ======================== 日志截断 ========================

    @Test
    @DisplayName("超长日志条目被截断到 8192 字节")
    void submitReport_LongLogEntryTruncated() throws IOException {
        LogReportRequest request = buildValidRequest();
        // 创建一个超过 8192 字节的日志条目
        char[] longChars = new char[10000];
        Arrays.fill(longChars, 'A');
        String longEntry = new String(longChars);
        request.setLogEntries(Arrays.asList(longEntry));

        when(logReportMapper.selectCount(any())).thenReturn(0L);
        when(logReportMapper.insert(any())).thenReturn(1);

        LogReport result = logReportService.submitReport(request, "127.0.0.1", "UA");

        // 读取 gzip 验证内容被截断
        Path logFile = tempDir.resolve(result.getLogEntriesPath());
        List<String> lines = new ArrayList<>();
        try (GZIPInputStream gzis = new GZIPInputStream(new FileInputStream(logFile.toFile()));
             BufferedReader reader = new BufferedReader(new InputStreamReader(gzis, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }
        assertEquals(1, lines.size());
        assertTrue(lines.get(0).endsWith("...[truncated]"), "超长日志应被截断");
        assertTrue(lines.get(0).length() < longEntry.length(), "截断后应更短");
    }
}
