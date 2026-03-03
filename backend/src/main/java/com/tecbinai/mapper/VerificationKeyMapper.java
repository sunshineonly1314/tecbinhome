package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.VerificationKey;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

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

    /**
     * CAS 原子消费升级码/扩展码：仅当 status='active' 时标记为 'exhausted'
     * 返回 affected rows，为 0 表示已被其他线程消费（双花防护）
     */
    @Update("UPDATE verification_keys SET status='exhausted', parent_key_id=#{parentKeyId}, activated_at=NOW() WHERE id=#{id} AND status='active'")
    int casConsumeKey(@Param("id") Long id, @Param("parentKeyId") Long parentKeyId);
}
