package com.tecbinai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tecbinai.entity.UpgradeLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 升级记录 Mapper
 */
@Mapper
public interface UpgradeLogMapper extends BaseMapper<UpgradeLog> {
}
