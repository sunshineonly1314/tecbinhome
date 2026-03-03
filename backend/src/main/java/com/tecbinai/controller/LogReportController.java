package com.tecbinai.controller;

import com.tecbinai.dto.*;
import com.tecbinai.entity.LogReport;
import com.tecbinai.service.LogReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.security.MessageDigest;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/log-report")
@RequiredArgsConstructor
public class LogReportController {

    private static final ZoneId CST = ZoneId.of("Asia/Shanghai");

    private final LogReportService logReportService;

    @Value("${log-report.admin.token:test-token-for-dev-20260222}")
    private String adminToken;

    // ======================== 用户端 API ========================

    /**
     * 提交日志报告 POST /submit
     */
    @PostMapping("/submit")
    public ResponseEntity<LogReportResponse> submit(
            @Valid @RequestBody LogReportRequest request,
            HttpServletRequest httpRequest
    ) {
        // User-Agent 前缀校验
        ResponseEntity<LogReportResponse> uaCheck = checkUserAgent(httpRequest);
        if (uaCheck != null) return uaCheck;

        String ua = httpRequest.getHeader("User-Agent");

        try {
            // 附件格式和大小验证
            if (request.getAttachments() != null) {
                for (int i = 0; i < request.getAttachments().size(); i++) {
                    String attachment = request.getAttachments().get(i);
                    if (!attachment.startsWith("data:image/")) {
                        return ResponseEntity.badRequest()
                                .body(LogReportResponse.fail("VALIDATION_ERROR", "图片格式无效"));
                    }
                    int commaIndex = attachment.indexOf(',');
                    if (commaIndex > 0) {
                        int base64Len = attachment.length() - commaIndex - 1;
                        int estimatedSize = base64Len * 3 / 4;
                        if (estimatedSize > 3 * 1024 * 1024) { // 3MB
                            return ResponseEntity.badRequest()
                                    .body(LogReportResponse.fail("VALIDATION_ERROR", "单张图片不能超过3MB"));
                        }
                    }
                }
            }

            // ISO 8601 时间戳格式验证
            if (!isValidIsoTimestamp(request.getCreatedAt())) {
                return ResponseEntity.badRequest()
                        .body(LogReportResponse.fail("VALIDATION_ERROR", "创建时间格式无效"));
            }
            if (request.getContext() != null && !isValidIsoTimestamp(request.getContext().getTimestamp())) {
                return ResponseEntity.badRequest()
                        .body(LogReportResponse.fail("VALIDATION_ERROR", "时间戳格式无效"));
            }

            // 幂等处理：ID 已存在则直接返回已有 ticketCode（不消耗配额）
            LogReport existing = logReportService.getById(request.getId());
            if (existing != null) {
                log.info("LOG-REPORT SUBMIT 幂等命中: reportId={}, ticketCode={}", request.getId(), existing.getTicketCode());
                return ResponseEntity.ok(LogReportResponse.submitSuccess(existing.getId(), existing.getTicketCode()));
            }

            // 频率限制检查
            if (logReportService.isRateLimited(request.getDeviceId())) {
                log.info("LOG-REPORT SUBMIT 频率限制: deviceId={}", request.getDeviceId());
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(LogReportResponse.rateLimited(
                                "每台设备每天最多提交2次日志报告",
                                logReportService.getNextRetryTime()));
            }

            // 提交报告
            String ipAddress = getClientIp(httpRequest);
            LogReport report = logReportService.submitReport(request, ipAddress, ua);

            return ResponseEntity.ok(LogReportResponse.submitSuccess(report.getId(), report.getTicketCode()));

        } catch (Exception e) {
            log.error("LOG-REPORT SUBMIT 失败: reportId={}", request.getId(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
        }
    }

    /**
     * 查询报告状态 GET /status
     */
    @GetMapping("/status")
    public ResponseEntity<LogReportResponse> status(
            @RequestParam String ticketCode,
            HttpServletRequest httpRequest
    ) {
        // User-Agent 前缀校验
        ResponseEntity<LogReportResponse> uaCheck = checkUserAgent(httpRequest);
        if (uaCheck != null) return uaCheck;

        // 工单码格式验证
        if (ticketCode == null || ticketCode.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(LogReportResponse.fail("VALIDATION_ERROR", "工单号格式无效"));
        }

        String code = ticketCode.trim().toUpperCase();
        if (code.length() != 6 || !code.matches("^[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{6}$")) {
            return ResponseEntity.badRequest()
                    .body(LogReportResponse.fail("VALIDATION_ERROR", "工单号格式无效"));
        }

        try {
            LogReport report = logReportService.getByTicketCode(code);
            if (report == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(LogReportResponse.fail("NOT_FOUND", "未找到对应的报告，请检查工单号是否正确"));
            }

            // 构建回复信息
            LogReportReplyDto replyDto = null;
            if (report.getReplyContent() != null && report.getRepliedAt() != null) {
                replyDto = LogReportReplyDto.builder()
                        .content(report.getReplyContent())
                        .repliedAt(report.getRepliedAt()
                                .atZone(CST)
                                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                        .build();
            }

            LogReportStatusDto statusDto = LogReportStatusDto.builder()
                    .ticketCode(report.getTicketCode())
                    .status(report.getStatus())
                    .description(report.getDescription())
                    .createdAt(report.getCreatedAt()
                            .atZone(CST)
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME))
                    .reply(replyDto)
                    .build();

            return ResponseEntity.ok(LogReportResponse.statusSuccess(statusDto));

        } catch (Exception e) {
            log.error("LOG-REPORT STATUS 查询失败: ticketCode={}", code, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
        }
    }

    /**
     * 健康检查 GET /health（不校验 UA）
     */
    @GetMapping("/health")
    public ResponseEntity<Object> health() {
        try {
            boolean dbOk = logReportService.checkDatabase();
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", dbOk ? "ok" : "error");
            result.put("timestamp", ZonedDateTime.now(CST)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            if (!dbOk) {
                result.put("message", "Database connection failed");
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
            }
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("LOG-REPORT HEALTH 检查失败", e);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("status", "error");
            result.put("timestamp", ZonedDateTime.now(CST)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            result.put("message", "Database connection failed");
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        }
    }

    // ======================== 管理端 API ========================

    /**
     * 报告列表 GET /admin/list
     */
    @GetMapping("/admin/list")
    public ResponseEntity<?> adminList(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String deviceId,
            @RequestParam(defaultValue = "20") int limit,
            HttpServletRequest httpRequest
    ) {
        // UA + Bearer Token 校验
        ResponseEntity<?> authCheck = checkAdminAuth(httpRequest);
        if (authCheck != null) return authCheck;

        if (limit < 1) limit = 20;
        if (limit > 100) limit = 100;

        try {
            List<LogReportAdminListItem> reports = logReportService.adminList(status, deviceId, limit);
            long total = logReportService.adminCount(status, deviceId);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("reports", reports);
            result.put("total", total);

            log.info("LOG-REPORT AUDIT admin/list status={} deviceId={} limit={} ip={} ua={}",
                    status, deviceId, limit, getClientIp(httpRequest), httpRequest.getHeader("User-Agent"));

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            log.error("LOG-REPORT admin/list 失败", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
        }
    }

    /**
     * 报告详情 GET /admin/detail/:ticketCode
     */
    @GetMapping("/admin/detail/{ticketCode}")
    public ResponseEntity<?> adminDetail(
            @PathVariable String ticketCode,
            HttpServletRequest httpRequest
    ) {
        // UA + Bearer Token 校验
        ResponseEntity<?> authCheck = checkAdminAuth(httpRequest);
        if (authCheck != null) return authCheck;

        String code = ticketCode.trim().toUpperCase();
        if (code.length() != 6 || !code.matches("^[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{6}$")) {
            return ResponseEntity.badRequest()
                    .body(LogReportResponse.fail("VALIDATION_ERROR", "工单号格式无效"));
        }

        try {
            LogReportAdminDetailDto detail = logReportService.adminDetail(code);
            if (detail == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(LogReportResponse.fail("NOT_FOUND", "未找到对应的报告，请检查工单号是否正确"));
            }

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("report", detail);

            log.info("LOG-REPORT AUDIT admin/detail ticketCode={} ip={} ua={}",
                    code, getClientIp(httpRequest), httpRequest.getHeader("User-Agent"));

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            log.error("LOG-REPORT admin/detail 失败: ticketCode={}", code, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
        }
    }

    /**
     * 回复报告 POST /admin/reply
     */
    @PostMapping("/admin/reply")
    public ResponseEntity<?> adminReply(
            @Valid @RequestBody LogReportAdminReplyRequest request,
            HttpServletRequest httpRequest
    ) {
        // UA + Bearer Token 校验
        ResponseEntity<?> authCheck = checkAdminAuth(httpRequest);
        if (authCheck != null) return authCheck;

        String code = request.getTicketCode().trim().toUpperCase();
        if (code.length() != 6 || !code.matches("^[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{6}$")) {
            return ResponseEntity.badRequest()
                    .body(LogReportResponse.fail("VALIDATION_ERROR", "工单号无效"));
        }

        try {
            LogReport report = logReportService.getByTicketCode(code);
            if (report == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(LogReportResponse.fail("NOT_FOUND", "工单号无效"));
            }

            // 确定新状态：默认 replied，可选传 closed
            String newStatus = "replied";
            if ("closed".equals(request.getStatus())) {
                newStatus = "closed";
            }

            logReportService.replyReport(report, request.getContent(), newStatus);

            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("message", "回复已发送");
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("ticketCode", code);
            data.put("status", newStatus);
            data.put("repliedAt", report.getRepliedAt()
                    .atZone(CST)
                    .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            result.put("data", data);

            log.info("LOG-REPORT AUDIT admin/reply ticketCode={} status={} ip={} ua={}",
                    code, newStatus, getClientIp(httpRequest), httpRequest.getHeader("User-Agent"));

            return ResponseEntity.ok(result);

        } catch (Exception e) {
            log.error("LOG-REPORT admin/reply 失败: ticketCode={}", code, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
        }
    }

    // ======================== Controller 级异常处理 ========================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<LogReportResponse> handleValidationException(MethodArgumentNotValidException e) {
        List<FieldError> fieldErrors = e.getBindingResult().getFieldErrors();
        String message = fieldErrors.isEmpty() ? "请求参数验证失败" : fieldErrors.get(0).getDefaultMessage();
        return ResponseEntity.badRequest()
                .body(LogReportResponse.fail("VALIDATION_ERROR", message));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<LogReportResponse> handleException(Exception e) {
        log.error("LOG-REPORT 未捕获异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(LogReportResponse.fail("INTERNAL_ERROR", "服务器内部错误，请稍后重试"));
    }

    // ======================== 校验方法 ========================

    /**
     * User-Agent 前缀校验：必须以 OpenClawCN- 开头
     */
    private ResponseEntity<LogReportResponse> checkUserAgent(HttpServletRequest request) {
        String ua = request.getHeader("User-Agent");
        if (ua == null || !ua.startsWith("OpenClawCN-")) {
            log.warn("LOG-REPORT 非法请求来源, UA={}, ip={}", ua, getClientIp(request));
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(LogReportResponse.fail("FORBIDDEN", "非法请求来源"));
        }
        return null;
    }

    /**
     * 管理端鉴权：UA 前缀校验 + Bearer Token 校验（常量时间比较防时序攻击）
     */
    private ResponseEntity<?> checkAdminAuth(HttpServletRequest request) {
        // UA 校验
        ResponseEntity<LogReportResponse> uaCheck = checkUserAgent(request);
        if (uaCheck != null) return uaCheck;

        // Bearer Token 校验
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(LogReportResponse.fail("UNAUTHORIZED", "认证失败，请检查凭据"));
        }
        String token = authHeader.substring(7).trim();
        if (!constantTimeEquals(adminToken, token)) {
            log.warn("LOG-REPORT admin 认证失败, ip={}, ua={}", getClientIp(request), request.getHeader("User-Agent"));
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(LogReportResponse.fail("UNAUTHORIZED", "认证失败，请检查凭据"));
        }
        return null;
    }

    /**
     * 常量时间字符串比较，防止时序攻击
     */
    private boolean constantTimeEquals(String expected, String actual) {
        byte[] a = expected.getBytes();
        byte[] b = actual.getBytes();
        return MessageDigest.isEqual(a, b);
    }

    private boolean isValidIsoTimestamp(String timestamp) {
        if (timestamp == null || timestamp.isEmpty()) return false;
        try {
            DateTimeFormatter.ISO_DATE_TIME.parse(timestamp);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
