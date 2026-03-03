package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知展示记录实体
 * 记录用户/设备已经看过哪些通知
 */
@Data
@TableName("notification_read_log")
public class NotificationReadLog {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 用户的key
     */
    private String keyValue;
    
    /**
     * 设备ID
     */
    private String deviceId;
    
    /**
     * 通知ID
     */
    private Long notificationId;
    
    /**
     * 展示时间
     */
    private LocalDateTime shownAt;
    
    /**
     * 用户行为: clicked/dismissed/closed
     */
    private String actionTaken;
}
