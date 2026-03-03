package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.VerificationKey;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 验证秘钥 Mapper
 */
@Mapper
public interface VerificationKeyMapper extends BaseMapper<VerificationKey> {
    
    /**
     * 根据用户 ID 查询验证秘钥列表
     */
    List<VerificationKey> selectByUserId(Long userId);
}
