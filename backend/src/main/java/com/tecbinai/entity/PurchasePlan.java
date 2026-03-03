package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("purchase_plans")
public class PurchasePlan {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String planId;
    private String name;
    private String badge;
    private String price;
    private String priceNote;
    private String description;
    private String features;       // JSON 数组字符串
    private String purchaseUrl;
    private Boolean highlight;
    private Integer sortOrder;
    private Boolean isEnabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
