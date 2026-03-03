package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.Skill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 技能 Mapper
 */
@Mapper
public interface SkillMapper extends BaseMapper<Skill> {

    /**
     * 增加查看次数
     */
    @Update("UPDATE skills SET view_count = view_count + 1 WHERE id = #{id} AND deleted = 0")
    int incrementViewCount(@Param("id") Long id);

    /**
     * 根据 skill_id 查询
     */
    default Skill selectBySkillId(String skillId) {
        return selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Skill>()
                .eq(Skill::getSkillId, skillId)
                .eq(Skill::getDeleted, 0));
    }

    /**
     * 根据 gitee_path 查询
     */
    default Skill selectByGiteePath(String giteePath) {
        return selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Skill>()
                .eq(Skill::getGiteePath, giteePath)
                .eq(Skill::getDeleted, 0));
    }
}
