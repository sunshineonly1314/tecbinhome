package com.tecbinai.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 登录响应
 */
@Data
@Builder
public class LoginResponse {
    
    private String token;
    private UserInfo user;
    
    @Data
    @Builder
    public static class UserInfo {
        private String id;
        private String username;
        private String nickname;
        private String avatar;
        private String email;
        private Boolean hasValidKey;
    }
}
