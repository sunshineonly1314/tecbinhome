package com.tecbinai.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 技能查询请求
 */
@Data
public class SkillQueryRequest {

    /**
     * 搜索关键词（匹配名称、描述、标签）
     */
    private String keyword;

    /**
     * 类型过滤：AI-PROMPT, AI-AGENT, TOOL-KIT, WORKFLOW, ENTERPRISE
     */
    private String type;

    /**
     * 难度过滤：BASIC, MEDIUM, EXPERT
     */
    private String difficulty;

    /**
     * 标签过滤
     */
    private String tag;

    /**
     * 排序字段：rating, viewCount, createdAt, updatedAt
     */
    private String sortBy = "sortOrder";

    /**
     * 排序方向：asc, desc
     */
    private String sortOrder = "asc";

    /**
     * 页码
     */
    @Min(1)
    private Integer page = 1;

    /**
     * 每页数量
     */
    @Min(1)
    @Max(100)
    private Integer pageSize = 20;
}
