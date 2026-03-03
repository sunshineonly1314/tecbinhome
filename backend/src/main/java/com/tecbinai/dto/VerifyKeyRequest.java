package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 验证秘钥请求 DTO
 */
@Data
public class VerifyKeyRequest {
    
    @NotBlank(message = "验证秘钥不能为空")
    private String key;
}
