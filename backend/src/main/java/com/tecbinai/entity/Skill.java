package com.tecbinai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 技能实体类
 * 对应 Gitee 仓库中的技能模块
 */
@Data
@Accessors(chain = true)
@TableName("skills")
public class Skill {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 技能唯一标识，如 SKILL-001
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
     * 图标名称或路径
     */
    private String icon;

    /**
     * 技能类型：AI-PROMPT, AI-AGENT, TOOL-KIT, WORKFLOW, ENTERPRISE
     */
    private String type;

    /**
     * 难度等级：BASIC, MEDIUM, EXPERT
     */
    private String difficulty;

    /**
     * 评分（1-5）
     */
    private Double rating;

    /**
     * 安装/查看次数
     */
    private Integer viewCount;

    /**
     * 简短描述
     */
    private String summary;

    /**
     * 详细描述（Markdown 格式）
     */
    @TableField("`description`")
    private String description;

    /**
     * 包含内容（JSON 数组格式）
     */
    private String includes;

    /**
     * 适用场景（JSON 数组格式）
     */
    private String useCases;

    /**
     * 下载链接
     */
    private String downloadUrl;

    /**
     * 搜索标签（JSON 数组格式）
     */
    private String tags;

    /**
     * Gitee 仓库中的路径
     */
    private String giteePath;

    /**
     * Gitee 上的最后提交 SHA
     */
    private String lastCommitSha;

    /**
     * 排序权重
     */
    private Integer sortOrder;

    /**
     * 是否启用
     */
    private Boolean enabled;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
