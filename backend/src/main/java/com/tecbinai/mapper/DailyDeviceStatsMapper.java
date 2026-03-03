package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.DailyDeviceStats;
import org.apache.ibatis.annotations.Mapper;

/**
 * 每日设备活跃统计 Mapper
 */
@Mapper
public interface DailyDeviceStatsMapper extends BaseMapper<DailyDeviceStats> {
}
