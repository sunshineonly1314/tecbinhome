package com.tecbinai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tecbinai.dto.ClientFeedbackContext;
import com.tecbinai.dto.ClientFeedbackRequest;
import com.tecbinai.entity.ClientFeedback;
import com.tecbinai.mapper.ClientFeedbackMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 客户端反馈服务
 * 
 * 处理来自 ClawdBot 客户端的反馈数据
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClientFeedbackService {
    
    private final ClientFeedbackMapper clientFeedbackMapper;
    private final ObjectMapper objectMapper;
    
    /**
     * 创建客户端反馈
     * 
     * @param request   反馈请求
     * @param ipAddress 客户端 IP 地址
     * @return 保存后的反馈实体
     */
    public ClientFeedback createFeedback(ClientFeedbackRequest request, String ipAddress) {
        ClientFeedback feedback = new ClientFeedback();
        
        // 基本信息
        feedback.setClientId(request.getId());
        feedback.setDeviceId(request.getDeviceId());
        feedback.setType(request.getType());
        feedback.setContent(request.getContent());
        feedback.setContact(request.getContact());
        
        // 附件处理 - 转为 JSON 存储
        if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
            feedback.setAttachments(toJson(request.getAttachments()));
        }
        
        // 上下文信息
        ClientFeedbackContext context = request.getContext();
        if (context != null) {
            feedback.setAppVersion(context.getVersion());
            feedback.setPlatform(context.getPlatform());
            feedback.setPage(context.getPage());
            feedback.setUserAgent(context.getUserAgent());
        }
        
        // 服务端补充信息
        feedback.setIpAddress(ipAddress);
        feedback.setStatus("pending");
        
        // 客户端创建时间解析
        if (request.getCreatedAt() != null) {
            feedback.setClientCreatedAt(parseIsoDateTime(request.getCreatedAt()));
        }
        
        // 服务端时间
        LocalDateTime now = LocalDateTime.now();
        feedback.setCreatedAt(now);
        feedback.setUpdatedAt(now);
        
        // 保存到数据库
        clientFeedbackMapper.insert(feedback);
        
        log.info("客户端反馈已保存: clientId={}, deviceId={}, type={}, serverId={}", 
                request.getId(), request.getDeviceId(), request.getType(), feedback.getId());
        
        return feedback;
    }
    
    /**
     * 检查反馈是否已存在（根据 clientId 去重）
     */
    public boolean existsByClientId(String clientId) {
        LambdaQueryWrapper<ClientFeedback> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ClientFeedback::getClientId, clientId);
        return clientFeedbackMapper.selectCount(wrapper) > 0;
    }
    
    /**
     * 根据 ID 查询反馈
     */
    public ClientFeedback getById(Long id) {
        return clientFeedbackMapper.selectById(id);
    }
    
    /**
     * 根据设备 ID 查询反馈列表
     */
    public List<ClientFeedback> listByDeviceId(String deviceId) {
        LambdaQueryWrapper<ClientFeedback> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ClientFeedback::getDeviceId, deviceId)
               .orderByDesc(ClientFeedback::getCreatedAt);
        return clientFeedbackMapper.selectList(wrapper);
    }
    
    /**
     * 分页查询反馈列表（管理员用）
     */
    public Page<ClientFeedback> listFeedback(int page, int size, String status, String type) {
        Page<ClientFeedback> pageParam = new Page<>(page, size);
        LambdaQueryWrapper<ClientFeedback> wrapper = new LambdaQueryWrapper<>();
        
        if (status != null && !status.isEmpty()) {
            wrapper.eq(ClientFeedback::getStatus, status);
        }
        
        if (type != null && !type.isEmpty()) {
            wrapper.eq(ClientFeedback::getType, type);
        }
        
        wrapper.orderByDesc(ClientFeedback::getCreatedAt);
        
        return clientFeedbackMapper.selectPage(pageParam, wrapper);
    }
    
    /**
     * 更新反馈状态（管理员用）
     */
    public void updateStatus(Long id, String status, String adminNote) {
        ClientFeedback feedback = clientFeedbackMapper.selectById(id);
        if (feedback != null) {
            feedback.setStatus(status);
            feedback.setAdminNote(adminNote);
            feedback.setUpdatedAt(LocalDateTime.now());
            clientFeedbackMapper.updateById(feedback);
            
            log.info("客户端反馈状态已更新: id={}, status={}", id, status);
        }
    }
    
    /**
     * 将对象转为 JSON 字符串
     */
    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("JSON 序列化失败", e);
            return "[]";
        }
    }
    
    /**
     * 解析 ISO 8601 格式的日期时间
     */
    private LocalDateTime parseIsoDateTime(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            // 尝试解析带时区的 ISO 8601 格式
            ZonedDateTime zdt = ZonedDateTime.parse(dateStr, DateTimeFormatter.ISO_DATE_TIME);
            return zdt.toLocalDateTime();
        } catch (DateTimeParseException e) {
            try {
                // 尝试解析不带时区的格式
                return LocalDateTime.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            } catch (DateTimeParseException e2) {
                log.warn("无法解析日期时间: {}", dateStr);
                return null;
            }
        }
    }
}
