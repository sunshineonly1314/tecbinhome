package com.tecbinai.controller;

import com.tecbinai.common.Result;
import com.tecbinai.dto.PageResult;
import com.tecbinai.dto.SkillDTO;
import com.tecbinai.dto.SkillQueryRequest;
import com.tecbinai.service.SkillService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 技能 API 控制器
 */
@RestController
@RequestMapping("/api/skills")
@RequiredArgsConstructor
public class SkillController {

    private final SkillService skillService;

    /**
     * 分页查询技能列表
     * GET /api/skills
     *
     * @param request 查询参数
     * @return 分页结果
     */
    @GetMapping
    public Result<PageResult<SkillDTO>> listSkills(@Valid SkillQueryRequest request) {
        PageResult<SkillDTO> result = skillService.querySkills(request);
        return Result.success(result);
    }

    /**
     * 获取技能详情（按数据库 ID）
     * GET /api/skills/{id}
     *
     * @param id 技能 ID
     * @return 技能详情
     */
    @GetMapping("/{id}")
    public Result<SkillDTO> getSkillById(@PathVariable Long id) {
        SkillDTO skill = skillService.getSkillById(id);
        if (skill == null) {
            return Result.fail("技能不存在");
        }

        // 增加查看次数
        skillService.incrementViewCount(id);

        return Result.success(skill);
    }

    /**
     * 获取技能详情（按 skillId）
     * GET /api/skills/by-skill-id/{skillId}
     *
     * @param skillId 技能标识，如 SKILL-001
     * @return 技能详情
     */
    @GetMapping("/by-skill-id/{skillId}")
    public Result<SkillDTO> getSkillBySkillId(@PathVariable String skillId) {
        SkillDTO skill = skillService.getSkillBySkillId(skillId);
        if (skill == null) {
            return Result.fail("技能不存在");
        }

        // 增加查看次数
        skillService.incrementViewCount(skill.getId());

        return Result.success(skill);
    }

    /**
     * 获取所有技能类型
     * GET /api/skills/types
     *
     * @return 类型列表
     */
    @GetMapping("/types")
    public Result<List<String>> getTypes() {
        return Result.success(skillService.getAllTypes());
    }

    /**
     * 获取所有标签
     * GET /api/skills/tags
     *
     * @return 标签列表
     */
    @GetMapping("/tags")
    public Result<List<String>> getTags() {
        return Result.success(skillService.getAllTags());
    }

    /**
     * 获取筛选选项（类型 + 难度 + 标签）- 带缓存
     * GET /api/skills/filters
     *
     * @return 筛选选项
     */
    @GetMapping("/filters")
    public Result<Map<String, Object>> getFilters() {
        return Result.success(skillService.getFiltersWithCache());
    }

    /**
     * 获取全部技能列表（精简版，用于前端缓存）
     * GET /api/skills/all
     * 
     * 返回所有技能的精简信息，前端缓存后本地过滤/搜索
     * 后端缓存1小时自动刷新
     *
     * @return 全部技能列表
     */
    @GetMapping("/all")
    public Result<List<SkillDTO>> getAllSkills() {
        return Result.success(skillService.getAllSkills());
    }

    /**
     * 手动触发同步（管理员接口）
     * POST /api/skills/sync
     *
     * @return 同步结果
     */
    @PostMapping("/sync")
    public Result<String> syncSkills() {
        try {
            skillService.manualSync();
            return Result.success("同步完成");
        } catch (Exception e) {
            return Result.fail("同步失败: " + e.getMessage());
        }
    }
}
