package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模型能力卡片实体
 */
@Data
@TableName("capability_cards")
public class CapabilityCards {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String cardsJson;

    private Integer cardsCount;

    private LocalDateTime publishedAt;

    private String sourceStats;

    private LocalDateTime createdAt;
}
