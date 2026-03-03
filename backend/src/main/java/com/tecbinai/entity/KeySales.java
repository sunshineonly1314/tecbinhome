package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 授权码销售记录
 */
@Data
@TableName("key_sales")
public class KeySales {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 授权码
     */
    private String keyValue;

    /**
     * 实际售价（元）
     */
    private BigDecimal salePrice;

    /**
     * 原价（元）
     */
    private BigDecimal originalPrice;

    /**
     * 折扣率（0.5=半价）
     */
    private BigDecimal discountRate;

    /**
     * 客户昵称/备注
     */
    private String customerName;

    /**
     * 客户联系方式（微信/QQ/手机）
     */
    private String customerContact;

    /**
     * 销售渠道：xianyu/wechat/direct/other
     */
    private String channel;

    /**
     * 外部订单号（闲鱼订单号等）
     */
    private String orderId;

    /**
     * 备注说明
     */
    private String remark;

    /**
     * 售出时间
     */
    private LocalDateTime soldAt;

    /**
     * 记录创建时间
     */
    private LocalDateTime createdAt;
}
