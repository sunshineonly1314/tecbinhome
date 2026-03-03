package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tecbinai.entity.User;
import com.tecbinai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 用户服务
 */
@Service
@RequiredArgsConstructor
public class UserService {
    
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    
    /**
     * 根据 ID 查询用户
     */
    public Optional<User> findById(Long id) {
        return Optional.ofNullable(userMapper.selectById(id));
    }
    
    /**
     * 根据用户名查询用户
     */
    public Optional<User> findByUsername(String username) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, username);
        return Optional.ofNullable(userMapper.selectOne(wrapper));
    }
    
    /**
     * 检查用户名是否存在
     */
    public boolean existsByUsername(String username) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUsername, username);
        return userMapper.selectCount(wrapper) > 0;
    }
    
    /**
     * 创建用户
     */
    public User createUser(String username, String password, String nickname, String email) {
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname != null ? nickname : username);
        user.setEmail(email);
        user.setAvatar("/images/default-avatar.png");
        
        userMapper.insert(user);
        return user;
    }
    
    /**
     * 验证密码
     */
    public boolean checkPassword(User user, String rawPassword) {
        return passwordEncoder.matches(rawPassword, user.getPassword());
    }
    
    /**
     * 修改密码
     */
    public void changePassword(Long userId, String newPassword) {
        User user = new User();
        user.setId(userId);
        user.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }
    
    /**
     * 更新用户信息
     */
    public User updateProfile(Long userId, String nickname, String avatar, String email) {
        User user = new User();
        user.setId(userId);
        if (nickname != null) user.setNickname(nickname);
        if (avatar != null) user.setAvatar(avatar);
        if (email != null) user.setEmail(email);
        
        userMapper.updateById(user);
        return findById(userId).orElse(null);
    }
    
    /**
     * 更新最后登录时间
     */
    public void updateLastLoginTime(Long userId) {
        User user = new User();
        user.setId(userId);
        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
    }
    
    /**
     * 获取所有用户列表（管理员用）
     */
    public List<User> findAllUsers() {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(User::getLastLoginAt);
        return userMapper.selectList(wrapper);
    }
    
    /**
     * 获取今日登录用户数
     */
    public long countTodayLoginUsers() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(User::getLastLoginAt, todayStart);
        return userMapper.selectCount(wrapper);
    }
    
    /**
     * 获取今日登录的用户列表
     */
    public List<User> findTodayLoginUsers() {
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(User::getLastLoginAt, todayStart);
        wrapper.orderByDesc(User::getLastLoginAt);
        return userMapper.selectList(wrapper);
    }
    
    /**
     * 获取总用户数
     */
    public long countAllUsers() {
        return userMapper.selectCount(null);
    }
}
