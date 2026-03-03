package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 请求 nonce 记录实体
 * 用于防止重放攻击
 */
@Data
@TableName("request_nonce_log")
public class RequestNonceLog {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 随机数
     */
    private String nonce;
    
    /**
     * 关联的授权码
     */
    private String keyValue;
    
    /**
     * 使用时间
     */
    private LocalDateTime usedAt;
}
