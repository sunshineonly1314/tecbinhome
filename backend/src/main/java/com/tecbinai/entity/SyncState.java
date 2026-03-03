package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 同步状态实体
 * 用于存储各类同步任务的状态信息
 */
@Data
@TableName("sync_state")
public class SyncState {

    /**
     * 主键 ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 同步类型标识（如: skills_proxy）
     */
    private String syncType;

    /**
     * 上次同步的版本号
     */
    private Long lastVersion;

    /**
     * 上次同步时间
     */
    private LocalDateTime lastSyncTime;

    /**
     * 上次同步的记录数
     */
    private Integer lastSyncCount;

    /**
     * 同步状态: SUCCESS, FAILED, IN_PROGRESS
     */
    private String status;

    /**
     * 备注信息
     */
    private String remark;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
