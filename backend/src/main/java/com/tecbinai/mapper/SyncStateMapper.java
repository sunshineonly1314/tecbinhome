package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.SyncState;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 同步状态 Mapper
 */
@Mapper
public interface SyncStateMapper extends BaseMapper<SyncState> {

    /**
     * 根据同步类型查询状态
     */
    @Select("SELECT * FROM sync_state WHERE sync_type = #{syncType} LIMIT 1")
    SyncState selectBySyncType(@Param("syncType") String syncType);
}
