package com.tecbinai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理后台 - 群二维码响应 DTO
 * 不含 qrcodeImage 原始字节，改为 base64 data URL
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SupportQrcodeResponse {

    private Long id;
    private String groupType;
    private String groupName;

    /**
     * 二维码图片 base64 data URL（data:image/png;base64,xxx）
     */
    private String qrcodeBase64;

    private String imageMime;
    private Boolean isEnabled;
    private Integer sortOrder;
    private Integer memberCount;
    private Integer maxMembers;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiredAt;
}
