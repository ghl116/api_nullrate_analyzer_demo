package com.syb.gateway.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 空值率统计结果实体 — 对应 t_field_null_rate_stat 表
 */
@Data
@TableName("t_field_null_rate_stat")
public class FieldNullRateStat {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 统计日期 */
    private LocalDate statDate;

    /** 接口编码 */
    private String apiCode;

    /** JSON 字段路径 */
    private String fieldPath;

    /** 记录总数 */
    private Integer totalCount;

    /** 空值记录数 */
    private Integer nullCount;

    /** 空值率（0~1） */
    private BigDecimal nullRate;

    /** 创建时间 */
    private LocalDateTime createTime;
}
