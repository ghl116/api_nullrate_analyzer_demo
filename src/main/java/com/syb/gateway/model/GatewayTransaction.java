package com.syb.gateway.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交易流水实体 — 对应 t_gateway_transaction 表
 */
@Data
@TableName("t_gateway_transaction")
public class GatewayTransaction {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 请求唯一标识 */
    private String requestId;

    /** 接口编码 */
    private String apiCode;

    /** 请求时间 */
    private LocalDateTime requestTime;

    /** 响应报文体 */
    private String responseBody;

    /** 响应码 */
    private String responseCode;

    /** 上游系统名称 */
    private String upstreamSystem;

    /** 处理状态：0-成功，其他-失败 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;
}
