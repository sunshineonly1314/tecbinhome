package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.RequestNonceLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 请求 nonce 记录 Mapper
 */
@Mapper
public interface RequestNonceLogMapper extends BaseMapper<RequestNonceLog> {
}
