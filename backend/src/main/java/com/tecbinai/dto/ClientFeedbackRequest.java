package com.tecbinai.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.util.List;

/**
 * ClawdBot 客户端反馈请求 DTO
 * 
 * 用于接收来自 ClawdBot 客户端的反馈数据
 * API: POST /api/api/v1/feedback/submit
 */
@Data
public class ClientFeedbackRequest {
    
    /**
     * 客户端生成的反馈 ID
     * 格式: fb-{random}-{random}
     */
    @NotBlank(message = "反馈ID不能为空")
    @Size(max = 64, message = "反馈ID不能超过64字符")
    private String id;
    
    /**
     * 设备 ID，用于关联用户设备
     */
    @NotBlank(message = "设备ID不能为空")
    @Size(max = 128, message = "设备ID不能超过128字符")
    private String deviceId;
    
    /**
     * 反馈类型: suggestion(建议) 或 bug(问题)
     */
    @NotBlank(message = "反馈类型不能为空")
    @Pattern(regexp = "^(suggestion|bug)$", message = "反馈类型只能是 suggestion 或 bug")
    private String type;
    
    /**
     * 反馈内容
     */
    @NotBlank(message = "反馈内容不能为空")
    @Size(max = 5000, message = "反馈内容不能超过5000字")
    private String content;
    
    /**
     * 联系方式（可选）
     */
    @Size(max = 200, message = "联系方式不能超过200字")
    private String contact;
    
    /**
     * 附件列表（Base64 编码的图片数据）
     * 最多支持 5 张图片
     */
    @Size(max = 5, message = "最多支持5张附件")
    private List<String> attachments;
    
    /**
     * 上下文信息
     */
    @Valid
    private ClientFeedbackContext context;
    
    /**
     * 客户端创建时间 (ISO 8601 格式)
     */
    @Size(max = 30, message = "创建时间格式不正确")
    private String createdAt;
}
