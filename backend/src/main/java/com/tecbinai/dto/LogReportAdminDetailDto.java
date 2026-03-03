package com.tecbinai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogReportAdminDetailDto {

    private String id;

    private String ticketCode;

    private String deviceId;

    private String description;

    private String status;

    private LogReportContext context;

    private List<String> logEntries;

    private LogReportAdminReplyDto reply;

    private String createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogReportAdminReplyDto {

        private String content;

        private String repliedAt;
    }
}
