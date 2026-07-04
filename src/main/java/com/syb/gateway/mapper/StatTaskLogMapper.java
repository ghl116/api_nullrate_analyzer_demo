package com.syb.gateway.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.syb.gateway.model.StatTaskLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 统计任务执行日志 Mapper
 * <p>
 * 使用 MyBatis-Plus BaseMapper 内置方法即可，无需自定义 SQL
 */
@Mapper
public interface StatTaskLogMapper extends BaseMapper<StatTaskLog> {
}
