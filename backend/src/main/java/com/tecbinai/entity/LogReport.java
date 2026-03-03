package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("log_reports")
public class LogReport {

    @TableId(type = IdType.INPUT)
    private String id;

    private String ticketCode;

    private String deviceId;

    private String description;

    private String status;

    private String replyContent;

    private LocalDateTime repliedAt;

    private String contextJson;

    private String logEntriesPath;

    private Integer logEntryCount;

    private String attachmentsJson;

    private Integer attachmentCount;

    /**
     * 服务端收到提交的时间（不可被客户端伪造，用于频率限制）
     */
    private LocalDateTime submittedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
