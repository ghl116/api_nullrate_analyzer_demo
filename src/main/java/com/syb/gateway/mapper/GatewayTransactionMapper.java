package com.syb.gateway.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.syb.gateway.model.GatewayTransaction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 交易流水 Mapper
 */
@Mapper
public interface GatewayTransactionMapper extends BaseMapper<GatewayTransaction> {

    /**
     * 查询指定日期范围内的所有接口编码（去重）
     *
     * @param startTime 开始时间（含）
     * @param endTime   结束时间（不含）
     * @return 去重后的接口编码列表
     */
    @Select("SELECT DISTINCT api_code FROM t_gateway_transaction " +
            "WHERE request_time >= #{startTime} AND request_time < #{endTime}")
    List<String> selectDistinctApiCodes(@Param("startTime") LocalDateTime startTime,
                                        @Param("endTime") LocalDateTime endTime);

    /**
     * 游标分页查询指定接口在日期范围内的流水记录（基于 id 升序）
     *
     * @param apiCode   接口编码
     * @param startTime 开始时间（含）
     * @param endTime   结束时间（不含）
     * @param lastId    上一页最后一条记录的 id，首次传 0
     * @param limit     每页条数
     * @return 流水记录列表
     */
    @Select("SELECT id, request_id, api_code, response_body, status FROM t_gateway_transaction " +
            "WHERE api_code = #{apiCode} " +
            "AND request_time >= #{startTime} AND request_time < #{endTime} " +
            "AND id > #{lastId} ORDER BY id ASC LIMIT #{limit}")
    List<GatewayTransaction> selectByApiCodeAndTimeRange(@Param("apiCode") String apiCode,
                                                         @Param("startTime") LocalDateTime startTime,
                                                         @Param("endTime") LocalDateTime endTime,
                                                         @Param("lastId") Long lastId,
                                                         @Param("limit") int limit);

    /**
     * 批量查询多个接口在日期范围内的流水记录（消除 N+1 查询）
     *
     * @param apiCodes  接口编码列表
     * @param startTime 开始时间（含）
     * @param endTime   结束时间（不含）
     * @return 所有匹配接口的流水记录列表
     */
    @Select({"<script>",
            "SELECT id, request_id, api_code, response_body, status FROM t_gateway_transaction",
            "WHERE request_time >= #{startTime} AND request_time &lt; #{endTime}",
            "AND api_code IN",
            "<foreach collection='apiCodes' item='code' open='(' separator=',' close=')'>",
            "#{code}",
            "</foreach>",
            "ORDER BY api_code, id ASC",
            "</script>"})
    List<GatewayTransaction> selectByApiCodesAndTimeRange(@Param("apiCodes") List<String> apiCodes,
                                                          @Param("startTime") LocalDateTime startTime,
                                                          @Param("endTime") LocalDateTime endTime);

    /**
     * 统计指定接口在日期范围内的记录总数
     *
     * @param apiCode   接口编码
     * @param startTime 开始时间（含）
     * @param endTime   结束时间（不含）
     * @return 记录总数
     */
    @Select("SELECT COUNT(*) FROM t_gateway_transaction " +
            "WHERE api_code = #{apiCode} " +
            "AND request_time >= #{startTime} AND request_time < #{endTime}")
    int countByApiCodeAndTimeRange(@Param("apiCode") String apiCode,
                                   @Param("startTime") LocalDateTime startTime,
                                   @Param("endTime") LocalDateTime endTime);
}
