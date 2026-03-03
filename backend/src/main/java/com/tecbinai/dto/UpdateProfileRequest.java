package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 更新用户信息请求
 */
@Data
public class UpdateProfileRequest {
    
    @Size(max = 20, message = "昵称长度不能超过20")
    private String nickname;
    
    private String avatar;
    
    private String email;
}
