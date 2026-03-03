package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LogReportResponse {

    private Boolean success;

    private String reportId;

    private String ticketCode;

    private String message;

    private String error;

    private String retryAfter;

    private LogReportStatusDto report;

    public static LogReportResponse submitSuccess(String reportId, String ticketCode) {
        return LogReportResponse.builder()
                .success(true)
                .reportId(reportId)
                .ticketCode(ticketCode)
                .message("报告已提交，工单号: " + ticketCode)
                .build();
    }

    public static LogReportResponse statusSuccess(LogReportStatusDto report) {
        return LogReportResponse.builder()
                .success(true)
                .report(report)
                .build();
    }

    public static LogReportResponse fail(String error, String message) {
        return LogReportResponse.builder()
                .success(false)
                .error(error)
                .message(message)
                .build();
    }

    public static LogReportResponse rateLimited(String message, String retryAfter) {
        return LogReportResponse.builder()
                .success(false)
                .error("RATE_LIMITED")
                .message(message)
                .retryAfter(retryAfter)
                .build();
    }
}
