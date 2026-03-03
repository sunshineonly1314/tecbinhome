package com.tecbinai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogReportAdminListItem {

    private String id;

    private String ticketCode;

    private String deviceId;

    private String description;

    private String status;

    private Integer logEntryCount;

    private String createdAt;
}
