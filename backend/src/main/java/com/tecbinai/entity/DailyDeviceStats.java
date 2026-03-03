package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日设备活跃统计快照
 */
@Data
@TableName("daily_device_stats")
public class DailyDeviceStats {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 统计日期
     */
    private LocalDate statDate;

    /**
     * 当日活跃设备数 (DAU)
     */
    private Integer dau;

    /**
     * 近30天活跃设备数 (MAU)
     */
    private Integer mau;

    /**
     * 总绑定设备数（isActive=true）
     */
    private Integer totalDevices;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
}
