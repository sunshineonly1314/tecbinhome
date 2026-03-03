package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tecbinai.entity.Feedback;
import com.tecbinai.mapper.FeedbackMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 用户反馈服务
 */
@Service
@RequiredArgsConstructor
public class FeedbackService {
    
    private final FeedbackMapper feedbackMapper;
    
    /**
     * 创建反馈
     */
    public Feedback createFeedback(String content, String contact, String page, String ipAddress, String userAgent) {
        Feedback feedback = new Feedback();
        feedback.setContent(content);
        feedback.setContact(contact);
        feedback.setPage(page);
        feedback.setIpAddress(ipAddress);
        feedback.setUserAgent(userAgent);
        feedback.setStatus("pending");
        feedback.setCreatedAt(LocalDateTime.now());
        feedback.setUpdatedAt(LocalDateTime.now());
        
        feedbackMapper.insert(feedback);
        return feedback;
    }
    
    /**
     * 分页查询反馈列表（管理员用）
     */
    public Page<Feedback> listFeedback(int page, int size, String status) {
        Page<Feedback> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<Feedback> wrapper = new LambdaQueryWrapper<>();
        
        if (status != null && !status.isEmpty()) {
            wrapper.eq(Feedback::getStatus, status);
        }
        
        wrapper.orderByDesc(Feedback::getCreatedAt);
        
        return feedbackMapper.selectPage(pageParam, wrapper);
    }
    
    /**
     * 更新反馈状态（管理员用）
     */
    public void updateStatus(Long id, String status, String adminNote) {
        Feedback feedback = feedbackMapper.selectById(id);
        if (feedback != null) {
            feedback.setStatus(status);
            feedback.setAdminNote(adminNote);
            feedback.setUpdatedAt(LocalDateTime.now());
            feedbackMapper.updateById(feedback);
        }
    }
}
