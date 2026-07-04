package com.syb.gateway.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.syb.gateway.model.FieldNullRateStat;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 空值率统计结果 Mapper
 */
@Mapper
public interface FieldNullRateStatMapper extends BaseMapper<FieldNullRateStat> {

    /**
     * 批量插入（先清空后插入，无需 ON DUPLICATE KEY UPDATE）
     *
     * @param list 统计结果列表
     * @return 受影响行数
     */
    @Insert({"<script>",
            "INSERT INTO t_field_null_rate_stat ",
            "(stat_date, api_code, field_path, total_count, null_count, null_rate) VALUES ",
            "<foreach collection='list' item='item' separator=','>",
            "(#{item.statDate}, #{item.apiCode}, #{item.fieldPath}, ",
            "#{item.totalCount}, #{item.nullCount}, #{item.nullRate})",
            "</foreach>",
            "</script>"})
    int batchInsert(@Param("list") List<FieldNullRateStat> list);

    /**
     * 按日期删除统计结果（统计前先清空旧数据）
     *
     * @param statDate 统计日期
     * @return 删除行数
     */
    @Delete("DELETE FROM t_field_null_rate_stat WHERE stat_date = #{statDate}")
    int deleteByStatDate(@Param("statDate") LocalDate statDate);

    /**
     * 按接口编码和日期范围查询统计结果
     *
     * @param apiCode   接口编码
     * @param startDate 开始日期（含）
     * @param endDate   结束日期（含）
     * @return 统计结果列表（按 stat_date 降序、field_path 升序）
     */
    @Select("SELECT * FROM t_field_null_rate_stat " +
            "WHERE api_code = #{apiCode} " +
            "AND stat_date >= #{startDate} AND stat_date <= #{endDate} " +
            "ORDER BY stat_date DESC, field_path ASC")
    List<FieldNullRateStat> selectByApiCodeAndDateRange(@Param("apiCode") String apiCode,
                                                        @Param("startDate") LocalDate startDate,
                                                        @Param("endDate") LocalDate endDate);

    /**
     * 按接口编码和指定日期查询统计结果
     *
     * @param apiCode  接口编码
     * @param statDate 统计日期
     * @return 统计结果列表（按 field_path 升序）
     */
    @Select("SELECT * FROM t_field_null_rate_stat " +
            "WHERE api_code = #{apiCode} AND stat_date = #{statDate} " +
            "ORDER BY field_path ASC")
    List<FieldNullRateStat> selectByApiCodeAndDate(@Param("apiCode") String apiCode,
                                                    @Param("statDate") LocalDate statDate);
}
