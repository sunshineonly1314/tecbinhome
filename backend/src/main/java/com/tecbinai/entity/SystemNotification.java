package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统通知实体
 * 用于配置推送给客户端的通知（新功能推广、续费提醒等）
 */
@Data
@TableName("system_notifications")
public class SystemNotification {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 通知类型: new_feature/renewal/upgrade/announcement/maintenance
     */
    private String notificationType;
    
    /**
     * 标题
     */
    private String title;
    
    /**
     * 内容
     */
    private String content;
    
    /**
     * 优先级（数字越大越优先）
     */
    private Integer priority;
    
    /**
     * 展示样式: dialog/banner/toast
     */
    private String displayStyle;
    
    /**
     * 目标等级: all/basic/test 等
     */
    private String targetTier;
    
    /**
     * 最低客户端版本
     */
    private String targetVersionMin;
    
    /**
     * 最高客户端版本
     */
    private String targetVersionMax;
    
    /**
     * 按钮文字
     */
    private String actionText;
    
    /**
     * 按钮链接
     */
    private String actionUrl;
    
    /**
     * 按钮行为: url/in_app/close
     */
    private String actionType;
    
    /**
     * 开始展示时间
     */
    private LocalDateTime startTime;
    
    /**
     * 结束展示时间
     */
    private LocalDateTime endTime;
    
    /**
     * 是否只展示一次
     */
    private Boolean showOnce;
    
    /**
     * 重复展示间隔(小时)
     */
    private Integer showIntervalHours;
    
    /**
     * 是否启用
     */
    private Boolean isActive;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
