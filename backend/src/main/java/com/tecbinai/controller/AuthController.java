package com.tecbinai.controller;

import com.tecbinai.common.PasswordValidator;
import com.tecbinai.common.Result;
import com.tecbinai.dto.LoginRequest;
import com.tecbinai.dto.LoginResponse;
import com.tecbinai.dto.RegisterRequest;
import com.tecbinai.entity.User;
import com.tecbinai.service.JwtService;
import com.tecbinai.service.LoginAttemptService;
import com.tecbinai.service.UserService;
import com.tecbinai.service.VerificationKeyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证控制器
 */
@Slf4j
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    
    private final UserService userService;
    private final JwtService jwtService;
    private final VerificationKeyService keyService;
    private final LoginAttemptService loginAttemptService;
    
    /**
     * 用户注册
     */
    @PostMapping("/register")
    public Result<?> register(@Validated @RequestBody RegisterRequest request) {
        // 检查用户名是否已存在
        if (userService.existsByUsername(request.getUsername())) {
            return Result.fail("用户名已存在");
        }
        
        // 验证密码强度
        List<String> passwordErrors = PasswordValidator.validate(request.getPassword());
        if (!passwordErrors.isEmpty()) {
            return Result.fail(passwordErrors.get(0));
        }
        
        // 创建用户
        User user = userService.createUser(
            request.getUsername(),
            request.getPassword(),
            request.getNickname(),
            request.getEmail()
        );
        
        log.info("新用户注册成功: {}", request.getUsername());
        
        // 生成 Token
        String token = jwtService.generateToken(user.getId());
        
        // 构建响应
        LoginResponse response = buildLoginResponse(user, token);
        return Result.success(response);
    }
    
    /**
     * 用户登录
     */
    @PostMapping("/login")
    public Result<?> login(@Validated @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String username = request.getUsername();
        String clientIp = getClientIp(httpRequest);

        // 检查 IP 是否被锁定（防撞库：同一 IP 对大量用户名尝试）
        if (loginAttemptService.isIpLocked(clientIp)) {
            int remainingMinutes = loginAttemptService.getIpRemainingLockMinutes(clientIp);
            log.warn("IP {} 尝试登录但已被锁定，剩余 {} 分钟", clientIp, remainingMinutes);
            return Result.fail("请求过于频繁，请 " + remainingMinutes + " 分钟后再试");
        }

        // 检查账户是否被锁定
        if (loginAttemptService.isLocked(username)) {
            int remainingMinutes = loginAttemptService.getRemainingLockMinutes(username);
            log.warn("用户 {} 尝试登录但账户已锁定，剩余 {} 分钟", username, remainingMinutes);
            return Result.fail("账户已被锁定，请 " + remainingMinutes + " 分钟后再试");
        }

        // 查找用户
        User user = userService.findByUsername(username)
                .orElse(null);

        if (user == null) {
            // 记录失败（即使用户不存在也记录，防止用户枚举）
            loginAttemptService.recordFailure(username);
            loginAttemptService.recordIpFailure(clientIp);
            int remaining = loginAttemptService.getRemainingAttempts(username);
            if (remaining > 0) {
                return Result.fail("用户名或密码错误，剩余尝试次数: " + remaining);
            } else {
                return Result.fail("登录失败次数过多，账户已被锁定30分钟");
            }
        }

        // 验证密码
        if (!userService.checkPassword(user, request.getPassword())) {
            loginAttemptService.recordFailure(username);
            loginAttemptService.recordIpFailure(clientIp);
            int remaining = loginAttemptService.getRemainingAttempts(username);
            if (remaining > 0) {
                return Result.fail("用户名或密码错误，剩余尝试次数: " + remaining);
            } else {
                return Result.fail("登录失败次数过多，账户已被锁定30分钟");
            }
        }

        // 登录成功，清除失败记录
        loginAttemptService.recordSuccess(username);
        log.info("用户 {} 登录成功, IP: {}", username, clientIp);
        
        // 更新最后登录时间
        userService.updateLastLoginTime(user.getId());
        
        // 生成 Token
        String token = jwtService.generateToken(user.getId());
        
        // 构建响应
        LoginResponse response = buildLoginResponse(user, token);
        return Result.success(response);
    }
    
    /**
     * 验证 Token
     */
    @GetMapping("/verify")
    public Result<?> verifyToken(@RequestHeader(value = "Authorization", required = false) String authHeader) {
        Map<String, Object> data = new HashMap<>();
        
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            data.put("valid", false);
            return Result.success(data);
        }
        
        String token = authHeader.substring(7);
        boolean valid = jwtService.validateToken(token);
        
        data.put("valid", valid);
        return Result.success(data);
    }
    
    /**
     * 退出登录
     */
    @PostMapping("/logout")
    public Result<?> logout() {
        // JWT 是无状态的，客户端删除 Token 即可
        return Result.success("退出成功");
    }
    
    /**
     * 获取客户端真实 IP（支持 Nginx 代理）
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Real-IP");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Forwarded-For");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // X-Forwarded-For may contain multiple IPs, take the first
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 构建登录响应
     */
    private LoginResponse buildLoginResponse(User user, String token) {
        boolean hasValidKey = keyService.hasValidKey(user.getId());
        
        return LoginResponse.builder()
                .token(token)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId().toString())
                        .username(user.getUsername())
                        .nickname(user.getNickname())
                        .avatar(user.getAvatar())
                        .email(user.getEmail())
                        .hasValidKey(hasValidKey)
                        .build())
                .build();
    }
}
