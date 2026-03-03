package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.ClientFeedback;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户端反馈 Mapper
 */
@Mapper
public interface ClientFeedbackMapper extends BaseMapper<ClientFeedback> {
}
