package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 热更新增量包实体
 */
@Data
@TableName("update_deltas")
public class UpdateDelta {

    @TableId(type = IdType.AUTO)
    private Integer id;

    private Integer releaseId;

    private String fromVersion;

    private String url;

    private Long size;

    private String sha256;

    private LocalDateTime createdAt;
}
