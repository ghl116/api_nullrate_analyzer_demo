package com.syb.gateway.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 统计任务执行日志实体 — 对应 t_stat_task_log 表
 */
@Data
@TableName("t_stat_task_log")
public class StatTaskLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 统计日期 */
    private LocalDate statDate;

    /** 接口编码 */
    private String apiCode;

    /** 任务状态：0-待执行，1-执行中，2-成功，3-失败 */
    private Integer taskStatus;

    /** 总记录数 */
    private Integer totalRecords;

    /** 已处理记录数 */
    private Integer processedCount;

    /** 错误记录数 */
    private Integer errorCount;

    /** 任务开始时间 */
    private LocalDateTime startTime;

    /** 任务结束时间 */
    private LocalDateTime endTime;

    /** 错误信息 */
    private String errorMsg;
}
