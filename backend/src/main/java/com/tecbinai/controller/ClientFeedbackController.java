package com.tecbinai.controller;

import com.tecbinai.dto.ClientFeedbackRequest;
import com.tecbinai.dto.ClientFeedbackResponse;
import com.tecbinai.entity.ClientFeedback;
import com.tecbinai.service.ClientFeedbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

/**
 * 客户端反馈 Controller
 * 
 * 接收来自 ClawdBot 客户端的反馈数据
 * 完整路径: POST /api/api/v1/feedback/submit
 * （context-path=/api + controller mapping=/api/v1/feedback）
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/feedback")
@RequiredArgsConstructor
public class ClientFeedbackController {
    
    private final ClientFeedbackService clientFeedbackService;
    
    /**
     * 提交客户端反馈
     * 
     * 接收来自 ClawdBot 客户端的反馈数据，支持：
     * - 反馈类型: suggestion(建议) / bug(问题)
     * - 设备绑定: 通过 deviceId 关联用户设备
     * - 附件上传: Base64 编码的图片数据
     * - 上下文信息: 版本、平台、页面等
     * 
     * @param request     反馈请求体
     * @param httpRequest HTTP 请求（用于获取 IP）
     * @return 响应结果
     */
    @PostMapping("/submit")
    public ResponseEntity<ClientFeedbackResponse> submitFeedback(
            @Valid @RequestBody ClientFeedbackRequest request,
            HttpServletRequest httpRequest
    ) {
        log.info("收到客户端反馈: clientId={}, deviceId={}, type={}", 
                request.getId(), request.getDeviceId(), request.getType());
        
        try {
            // 检查是否已存在相同的 clientId（防止重复提交）
            if (clientFeedbackService.existsByClientId(request.getId())) {
                log.info("反馈已存在，跳过重复提交: clientId={}", request.getId());
                return ResponseEntity.ok(ClientFeedbackResponse.builder()
                        .success(true)
                        .feedbackId(request.getId())
                        .message("反馈已接收（重复提交）")
                        .build());
            }
            
            // 获取客户端 IP
            String ipAddress = getClientIp(httpRequest);
            
            // 保存反馈
            ClientFeedback feedback = clientFeedbackService.createFeedback(request, ipAddress);
            
            return ResponseEntity.ok(ClientFeedbackResponse.success(feedback.getId()));
            
        } catch (Exception e) {
            log.error("保存客户端反馈失败: clientId={}", request.getId(), e);
            return ResponseEntity.internalServerError()
                    .body(ClientFeedbackResponse.fail("服务器内部错误，请稍后重试"));
        }
    }
    
    /**
     * 健康检查接口
     * 
     * 用于客户端检测服务是否可用
     */
    @GetMapping("/health")
    public ResponseEntity<ClientFeedbackResponse> health() {
        return ResponseEntity.ok(ClientFeedbackResponse.builder()
                .success(true)
                .message("服务正常")
                .build());
    }
    
    /**
     * 获取客户端 IP 地址
     * 支持代理场景下的真实 IP 获取
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多个代理时取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
