package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客户端反馈实体
 * 
 * 用于存储来自 ClawdBot 客户端的反馈数据
 * 与网页版 Feedback 表分离，数据结构更丰富
 */
@Data
@TableName("client_feedback")
public class ClientFeedback {
    
    /**
     * 服务端自增 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 客户端生成的反馈 ID
     */
    private String clientId;
    
    /**
     * 设备 ID
     */
    private String deviceId;
    
    /**
     * 反馈类型: suggestion(建议), bug(问题)
     */
    private String type;
    
    /**
     * 反馈内容
     */
    private String content;
    
    /**
     * 联系方式
     */
    private String contact;
    
    /**
     * 附件 (JSON 数组，存储 Base64 图片)
     */
    private String attachments;
    
    /**
     * ClawdBot 版本号
     */
    private String appVersion;
    
    /**
     * 操作系统平台
     */
    private String platform;
    
    /**
     * 来源页面
     */
    private String page;
    
    /**
     * User Agent
     */
    private String userAgent;
    
    /**
     * IP 地址
     */
    private String ipAddress;
    
    /**
     * 状态: pending-待处理, processed-已处理, ignored-已忽略
     */
    private String status;
    
    /**
     * 管理员备注
     */
    private String adminNote;
    
    /**
     * 客户端创建时间
     */
    private LocalDateTime clientCreatedAt;
    
    /**
     * 服务端创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
