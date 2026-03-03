package com.tecbinai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 客户端反馈响应 DTO
 * 
 * 响应格式:
 * {
 *   "success": true,
 *   "feedbackId": "服务端生成的ID",
 *   "message": "可选消息"
 * }
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClientFeedbackResponse {
    
    /**
     * 是否成功
     */
    private Boolean success;
    
    /**
     * 服务端生成的反馈 ID
     */
    private String feedbackId;
    
    /**
     * 响应消息
     */
    private String message;
    
    /**
     * 创建成功响应
     */
    public static ClientFeedbackResponse success(Long id) {
        return ClientFeedbackResponse.builder()
                .success(true)
                .feedbackId(String.valueOf(id))
                .message("反馈提交成功")
                .build();
    }
    
    /**
     * 创建成功响应（带自定义消息）
     */
    public static ClientFeedbackResponse success(Long id, String message) {
        return ClientFeedbackResponse.builder()
                .success(true)
                .feedbackId(String.valueOf(id))
                .message(message)
                .build();
    }
    
    /**
     * 创建失败响应
     */
    public static ClientFeedbackResponse fail(String message) {
        return ClientFeedbackResponse.builder()
                .success(false)
                .feedbackId(null)
                .message(message)
                .build();
    }
}
