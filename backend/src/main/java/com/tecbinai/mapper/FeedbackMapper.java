package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.Feedback;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户反馈 Mapper
 */
@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {
}
