package com.tecbinai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 技能响应 DTO
 */
@Data
public class SkillDTO {

    private Long id;
    
    /**
     * 技能唯一标识
     */
    private String skillId;

    /**
     * 技能名称（中文）
     */
    private String name;

    /**
     * 技能名称（英文）
     */
    private String nameEn;

    /**
     * 图标
     */
    private String icon;

    /**
     * 类型
     */
    private String type;

    /**
     * 难度
     */
    private String difficulty;

    /**
     * 评分
     */
    private Double rating;

    /**
     * 查看次数
     */
    private Integer viewCount;

    /**
     * 简短描述
     */
    private String summary;

    /**
     * 详细描述
     */
    private String description;

    /**
     * 包含内容列表
     */
    private List<String> includes;

    /**
     * 适用场景列表
     */
    private List<String> useCases;

    /**
     * 下载链接
     */
    private String downloadUrl;

    /**
     * 标签列表
     */
    private List<String> tags;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
}
