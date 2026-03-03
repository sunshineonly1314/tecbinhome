package com.tecbinai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogReportStatusDto {

    private String ticketCode;

    private String status;

    private String description;

    private String createdAt;

    private LogReportReplyDto reply;
}
