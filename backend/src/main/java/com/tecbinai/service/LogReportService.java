package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.LogReportAdminDetailDto;
import com.tecbinai.dto.LogReportAdminListItem;
import com.tecbinai.dto.LogReportContext;
import com.tecbinai.dto.LogReportRequest;
import com.tecbinai.entity.LogReport;
import com.tecbinai.mapper.LogReportMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class LogReportService {

    private static final ZoneId CST = ZoneId.of("Asia/Shanghai");
    private static final String TICKET_CHARSET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    private static final int TICKET_CODE_LENGTH = 6;
    private static final int MAX_DAILY_SUBMISSIONS = 2;
    private static final int MAX_LOG_ENTRY_BYTES = 8192;
    private static final int MAX_ATTACHMENT_BYTES = 3 * 1024 * 1024; // 3MB
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/png", "image/jpeg", "image/gif", "image/webp"
    );

    private final LogReportMapper logReportMapper;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${log-report.storage-path:/data/log-reports}")
    private String storagePath;

    /**
     * 提交日志报告
     */
    public LogReport submitReport(LogReportRequest request, String ipAddress, String userAgent) {
        // 生成工单码
        String ticketCode = generateTicketCode();

        // 构建实体
        LogReport report = new LogReport();
        report.setId(request.getId());
        report.setTicketCode(ticketCode);
        report.setDeviceId(request.getDeviceId());
        report.setDescription(HtmlUtils.htmlEscape(request.getDescription()));
        report.setStatus("pending");

        // 序列化 context
        report.setContextJson(toJson(request.getContext()));

        // 日志条数
        report.setLogEntryCount(request.getLogEntries().size());

        // 构建存储目录
        LocalDate today = LocalDate.now(CST);
        String datePath = today.format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String reportDir = datePath + "/" + request.getId();

        // 存储日志到磁盘
        String logPath = saveLogEntries(reportDir, request.getLogEntries());
        report.setLogEntriesPath(logPath);

        // 存储附件到磁盘
        int attachmentCount = 0;
        if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
            List<String> attachmentPaths = saveAttachments(reportDir, request.getAttachments());
            report.setAttachmentsJson(toJson(attachmentPaths));
            attachmentCount = attachmentPaths.size();
        }
        report.setAttachmentCount(attachmentCount);

        // 服务端提交时间（不可被客户端伪造，用于频率限制）
        report.setSubmittedAt(LocalDateTime.now(CST));

        // 解析客户端创建时间
        report.setCreatedAt(parseIsoDateTime(request.getCreatedAt()));
        if (report.getCreatedAt() == null) {
            report.setCreatedAt(LocalDateTime.now(CST));
        }

        // 插入数据库
        logReportMapper.insert(report);

        log.info("LOG-REPORT SUBMIT reportId={} deviceId={} descLen={} attachments={} logEntries={} ip={} ua={} result=SUCCESS ticketCode={}",
                request.getId(),
                request.getDeviceId(),
                request.getDescription().length(),
                attachmentCount,
                request.getLogEntries().size(),
                ipAddress,
                userAgent,
                ticketCode);

        return report;
    }

    /**
     * 通过 ID 查询报告（用于幂等检查）
     */
    public LogReport getById(String id) {
        return logReportMapper.selectById(id);
    }

    /**
     * 检查频率限制：每台设备每自然日（CST）最多 2 次
     * 使用 submittedAt（服务端时间）而非 createdAt（客户端时间），防止伪造绕过
     */
    public boolean isRateLimited(String deviceId) {
        LocalDate today = LocalDate.now(CST);
        LocalDateTime startOfDay = today.atStartOfDay();

        LambdaQueryWrapper<LogReport> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LogReport::getDeviceId, deviceId)
               .ge(LogReport::getSubmittedAt, startOfDay);
        long count = logReportMapper.selectCount(wrapper);

        return count >= MAX_DAILY_SUBMISSIONS;
    }

    /**
     * 获取下次可提交时间（次日零点 CST）
     */
    public String getNextRetryTime() {
        LocalDate tomorrow = LocalDate.now(CST).plusDays(1);
        ZonedDateTime nextMidnight = tomorrow.atStartOfDay(CST);
        return nextMidnight.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /**
     * 通过工单码查询报告
     */
    public LogReport getByTicketCode(String ticketCode) {
        LambdaQueryWrapper<LogReport> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LogReport::getTicketCode, ticketCode.trim().toUpperCase());
        return logReportMapper.selectOne(wrapper);
    }

    /**
     * 检查数据库连接（健康检查用）
     */
    public boolean checkDatabase() {
        try {
            logReportMapper.selectCount(new LambdaQueryWrapper<LogReport>().last("LIMIT 1"));
            return true;
        } catch (Exception e) {
            log.error("数据库健康检查失败", e);
            return false;
        }
    }

    // ======================== 管理端方法 ========================

    /**
     * 管理端：查询报告列表
     */
    public List<LogReportAdminListItem> adminList(String status, String deviceId, int limit) {
        LambdaQueryWrapper<LogReport> wrapper = buildAdminQueryWrapper(status, deviceId);
        wrapper.orderByDesc(LogReport::getCreatedAt);
        wrapper.last("LIMIT " + Math.min(Math.max(limit, 1), 100));

        List<LogReport> reports = logReportMapper.selectList(wrapper);

        List<LogReportAdminListItem> items = new ArrayList<>();
        for (LogReport report : reports) {
            items.add(LogReportAdminListItem.builder()
                    .id(report.getId())
                    .ticketCode(report.getTicketCode())
                    .deviceId(report.getDeviceId())
                    .description(report.getDescription())
                    .status(report.getStatus())
                    .logEntryCount(report.getLogEntryCount() != null ? report.getLogEntryCount() : 0)
                    .createdAt(formatDateTime(report.getCreatedAt()))
                    .build());
        }
        return items;
    }

    /**
     * 管理端：查询符合条件的总数
     */
    public long adminCount(String status, String deviceId) {
        return logReportMapper.selectCount(buildAdminQueryWrapper(status, deviceId));
    }

    /**
     * 管理端：查询报告详情（含解压日志）
     */
    public LogReportAdminDetailDto adminDetail(String ticketCode) {
        LogReport report = getByTicketCode(ticketCode);
        if (report == null) return null;

        // 从 gzip 文件读取日志
        List<String> logEntries = readLogEntries(report.getLogEntriesPath());

        // 解析 context JSON
        LogReportContext context = parseContext(report.getContextJson());

        // 构建回复信息
        LogReportAdminDetailDto.LogReportAdminReplyDto replyDto = null;
        if (report.getReplyContent() != null && report.getRepliedAt() != null) {
            replyDto = LogReportAdminDetailDto.LogReportAdminReplyDto.builder()
                    .content(report.getReplyContent())
                    .repliedAt(formatDateTime(report.getRepliedAt()))
                    .build();
        }

        return LogReportAdminDetailDto.builder()
                .id(report.getId())
                .ticketCode(report.getTicketCode())
                .deviceId(report.getDeviceId())
                .description(report.getDescription())
                .status(report.getStatus())
                .context(context)
                .logEntries(logEntries)
                .reply(replyDto)
                .createdAt(formatDateTime(report.getCreatedAt()))
                .build();
    }

    /**
     * 管理端：回复报告
     */
    public void replyReport(LogReport report, String content, String newStatus) {
        LocalDateTime now = LocalDateTime.now(CST);

        LambdaUpdateWrapper<LogReport> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(LogReport::getId, report.getId())
               .set(LogReport::getReplyContent, HtmlUtils.htmlEscape(content))
               .set(LogReport::getStatus, newStatus)
               .set(LogReport::getRepliedAt, now)
               .set(LogReport::getUpdatedAt, now);
        int rows = logReportMapper.update(null, wrapper);
        if (rows == 0) {
            throw new RuntimeException("更新工单回复失败，记录不存在或已被删除");
        }

        // 更新传入的实体（用于 Controller 返回）
        report.setRepliedAt(now);
        report.setStatus(newStatus);
    }

    // ======================== 私有方法 ========================

    /**
     * 构建管理端查询条件
     */
    private LambdaQueryWrapper<LogReport> buildAdminQueryWrapper(String status, String deviceId) {
        LambdaQueryWrapper<LogReport> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) {
            wrapper.eq(LogReport::getStatus, status);
        }
        if (deviceId != null && !deviceId.isEmpty()) {
            wrapper.eq(LogReport::getDeviceId, deviceId);
        }
        return wrapper;
    }

    /**
     * 格式化 LocalDateTime 为 ISO 8601 带时区字符串
     */
    private String formatDateTime(LocalDateTime dateTime) {
        return dateTime.atZone(CST).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /**
     * 生成 6 位工单码，确保唯一
     */
    private String generateTicketCode() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(TICKET_CODE_LENGTH);
            for (int i = 0; i < TICKET_CODE_LENGTH; i++) {
                sb.append(TICKET_CHARSET.charAt(secureRandom.nextInt(TICKET_CHARSET.length())));
            }
            String code = sb.toString();

            LambdaQueryWrapper<LogReport> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(LogReport::getTicketCode, code);
            if (logReportMapper.selectCount(wrapper) == 0) {
                return code;
            }
            log.warn("工单码碰撞，重新生成: {}", code);
        }
        throw new RuntimeException("无法生成唯一工单码，请稍后重试");
    }

    /**
     * 将日志条目压缩存储到磁盘
     */
    private String saveLogEntries(String reportDir, List<String> logEntries) {
        String relativePath = reportDir + "/logs.jsonl.gz";
        Path fullPath = Paths.get(storagePath, relativePath);

        try {
            Files.createDirectories(fullPath.getParent());

            try (GZIPOutputStream gzos = new GZIPOutputStream(new FileOutputStream(fullPath.toFile()));
                 OutputStreamWriter writer = new OutputStreamWriter(gzos, StandardCharsets.UTF_8)) {

                for (String entry : logEntries) {
                    String line = truncateIfNeeded(entry, MAX_LOG_ENTRY_BYTES);
                    writer.write(line);
                    writer.write('\n');
                }
            }

            log.debug("日志文件已存储: {}", fullPath);
        } catch (IOException e) {
            log.error("存储日志文件失败: {}", fullPath, e);
            throw new RuntimeException("存储日志文件失败", e);
        }

        return relativePath;
    }

    /**
     * 从 gzip 文件中读取日志条目
     */
    private List<String> readLogEntries(String logEntriesPath) {
        if (logEntriesPath == null || logEntriesPath.isEmpty()) {
            return Collections.emptyList();
        }

        Path fullPath = Paths.get(storagePath, logEntriesPath);
        if (!Files.exists(fullPath)) {
            log.warn("日志文件不存在: {}", fullPath);
            return Collections.emptyList();
        }

        List<String> entries = new ArrayList<>();
        try (GZIPInputStream gzis = new GZIPInputStream(new FileInputStream(fullPath.toFile()));
             BufferedReader reader = new BufferedReader(new InputStreamReader(gzis, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                entries.add(line);
            }
        } catch (IOException e) {
            log.error("读取日志文件失败: {}", fullPath, e);
        }
        return entries;
    }

    /**
     * 解码并存储附件到磁盘
     */
    private List<String> saveAttachments(String reportDir, List<String> attachments) {
        List<String> savedPaths = new ArrayList<>();

        for (int i = 0; i < attachments.size(); i++) {
            String dataUrl = attachments.get(i);

            if (!dataUrl.startsWith("data:image/")) {
                log.warn("附件 {} 格式无效，跳过", i + 1);
                continue;
            }

            int commaIndex = dataUrl.indexOf(',');
            if (commaIndex < 0) {
                log.warn("附件 {} data URL 格式无效，跳过", i + 1);
                continue;
            }

            // 提取 MIME 类型
            String header = dataUrl.substring(0, commaIndex);
            int semicolonIndex = header.indexOf(';');
            if (semicolonIndex < 0) {
                log.warn("附件 {} data URL 缺少 ;base64 标记，跳过", i + 1);
                continue;
            }
            String mimeType = header.substring(5, semicolonIndex);
            if (!ALLOWED_IMAGE_TYPES.contains(mimeType)) {
                log.warn("附件 {} MIME 类型不允许: {}，跳过", i + 1, mimeType);
                continue;
            }

            // 解码 base64
            String base64Data = dataUrl.substring(commaIndex + 1);
            byte[] imageBytes;
            try {
                imageBytes = Base64.getDecoder().decode(base64Data);
            } catch (IllegalArgumentException e) {
                log.warn("附件 {} base64 解码失败，跳过", i + 1);
                continue;
            }

            // 验证大小
            if (imageBytes.length > MAX_ATTACHMENT_BYTES) {
                log.warn("附件 {} 大小 {} 超过限制 {}，跳过", i + 1, imageBytes.length, MAX_ATTACHMENT_BYTES);
                continue;
            }

            // 确定文件扩展名
            String ext = getExtensionFromMime(mimeType);
            String relativePath = reportDir + "/attachment-" + (i + 1) + "." + ext;
            Path fullPath = Paths.get(storagePath, relativePath);

            try {
                Files.createDirectories(fullPath.getParent());
                Files.write(fullPath, imageBytes);
                savedPaths.add(relativePath);
                log.debug("附件已存储: {}", fullPath);
            } catch (IOException e) {
                log.error("存储附件失败: {}", fullPath, e);
            }
        }

        return savedPaths;
    }

    private LogReportContext parseContext(String contextJson) {
        if (contextJson == null || contextJson.isEmpty()) return null;
        try {
            return objectMapper.readValue(contextJson, LogReportContext.class);
        } catch (JsonProcessingException e) {
            log.error("解析 context JSON 失败", e);
            return null;
        }
    }

    private String truncateIfNeeded(String text, int maxBytes) {
        if (text == null) return "";
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return text;
        }
        String truncated = new String(bytes, 0, maxBytes, StandardCharsets.UTF_8);
        return truncated + "...[truncated]";
    }

    private String getExtensionFromMime(String mimeType) {
        switch (mimeType) {
            case "image/png": return "png";
            case "image/jpeg": return "jpg";
            case "image/gif": return "gif";
            case "image/webp": return "webp";
            default: return "bin";
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("JSON 序列化失败", e);
            return "{}";
        }
    }

    private LocalDateTime parseIsoDateTime(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return null;
        try {
            ZonedDateTime zdt = ZonedDateTime.parse(dateStr, DateTimeFormatter.ISO_DATE_TIME);
            return zdt.toLocalDateTime();
        } catch (DateTimeParseException e) {
            try {
                return LocalDateTime.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException e2) {
                log.warn("无法解析日期时间: {}", dateStr);
                return null;
            }
        }
    }
}
