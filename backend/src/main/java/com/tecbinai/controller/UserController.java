package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.dto.ChangePasswordRequest;
import com.tecbinai.dto.DeviceListResponse;
import com.tecbinai.dto.UpdateProfileRequest;
import com.tecbinai.entity.User;
import com.tecbinai.entity.VerificationKey;
import com.tecbinai.security.CurrentUser;
import com.tecbinai.service.LicenseService;
import com.tecbinai.service.UserService;
import com.tecbinai.service.VerificationKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {
    
    private final UserService userService;
    private final VerificationKeyService keyService;
    private final LicenseService licenseService;
    
    /**
     * 获取当前用户信息
     */
    @GetMapping("/profile")
    public Result<?> getProfile(@CurrentUser Long userId) {
        return userService.findById(userId)
                .map(user -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put("id", user.getId().toString());
                    data.put("username", user.getUsername());
                    data.put("nickname", user.getNickname());
                    data.put("avatar", user.getAvatar());
                    data.put("email", user.getEmail());
                    data.put("hasValidKey", keyService.hasValidKey(userId));
                    return Result.success(data);
                })
                .orElse(Result.fail("用户不存在"));
    }
    
    /**
     * 更新用户信息
     */
    @PutMapping("/profile")
    public Result<?> updateProfile(@CurrentUser Long userId, 
                                   @Validated @RequestBody UpdateProfileRequest request) {
        User user = userService.updateProfile(
            userId,
            request.getNickname(),
            request.getAvatar(),
            request.getEmail()
        );
        
        if (user == null) {
            return Result.fail("用户不存在");
        }
        
        Map<String, Object> data = new HashMap<>();
        data.put("id", user.getId().toString());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        data.put("avatar", user.getAvatar());
        data.put("email", user.getEmail());
        return Result.success(data);
    }
    
    /**
     * 修改密码
     */
    @PutMapping("/password")
    public Result<?> changePassword(@CurrentUser Long userId,
                                    @Validated @RequestBody ChangePasswordRequest request) {
        User user = userService.findById(userId).orElse(null);
        if (user == null) {
            return Result.fail("用户不存在");
        }
        
        // 验证旧密码
        if (!userService.checkPassword(user, request.getOldPassword())) {
            return Result.fail("旧密码错误");
        }
        
        // 修改密码
        userService.changePassword(userId, request.getNewPassword());
        return Result.success("密码修改成功");
    }
    
    /**
     * 获取用户的验证秘钥列表
     */
    @GetMapping("/keys")
    public Result<?> getKeys(@CurrentUser Long userId) {
        List<VerificationKey> keys = keyService.findByUserId(userId);
        return Result.success(keys);
    }
    
    /**
     * 获取某个密钥绑定的设备列表
     */
    @GetMapping("/keys/{keyId}/devices")
    public Result<?> getKeyDevices(@CurrentUser Long userId, @PathVariable Long keyId) {
        // 验证密钥属于当前用户
        VerificationKey key = keyService.findById(keyId);
        if (key == null) {
            return Result.fail("密钥不存在");
        }
        if (!userId.equals(key.getUserId())) {
            return Result.fail("无权访问此密钥");
        }
        
        // 获取设备列表
        DeviceListResponse devices = licenseService.getDeviceList(key.getKeyValue(), null);
        if (devices == null) {
            return Result.fail("获取设备列表失败");
        }
        
        return Result.success(devices);
    }
    
    /**
     * 解绑某个设备
     */
    @DeleteMapping("/keys/{keyId}/devices/{deviceId}")
    public Result<?> unbindDevice(@CurrentUser Long userId, 
                                  @PathVariable Long keyId,
                                  @PathVariable String deviceId) {
        // 验证密钥属于当前用户
        VerificationKey key = keyService.findById(keyId);
        if (key == null) {
            return Result.fail("密钥不存在");
        }
        if (!userId.equals(key.getUserId())) {
            return Result.fail("无权操作此密钥");
        }
        
        // 解绑设备
        boolean success = licenseService.unbindDevice(key.getKeyValue(), deviceId);
        if (!success) {
            return Result.fail("解绑失败，设备可能不存在");
        }
        
        return Result.success("设备解绑成功");
    }
}
