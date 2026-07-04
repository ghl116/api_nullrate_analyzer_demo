-- ============================================================
-- V2: 建表 DDL（通过 Spring Boot SQL Init 自动执行）
-- 所有语句使用 CREATE TABLE IF NOT EXISTS，保证幂等
-- ============================================================

-- 交易流水表（模拟已有表）
CREATE TABLE IF NOT EXISTS t_gateway_transaction (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    request_id      VARCHAR(64)  NOT NULL COMMENT '请求唯一ID',
    api_code        VARCHAR(128) NOT NULL COMMENT '接口编码/路径',
    request_time    DATETIME     NOT NULL COMMENT '请求时间',
    response_body   TEXT         COMMENT '返回报文JSON（原始字符串）',
    response_code   VARCHAR(32)  COMMENT '响应码',
    upstream_system VARCHAR(64)  COMMENT '上游系统标识',
    status          TINYINT      COMMENT '状态: 0-成功 1-失败',
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_api_time (api_code, request_time),
    INDEX idx_request_time (request_time)
) COMMENT '网关交易流水表';

-- 字段空值率统计结果表
CREATE TABLE IF NOT EXISTS t_field_null_rate_stat (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    stat_date       DATE         NOT NULL COMMENT '统计日期',
    api_code        VARCHAR(128) NOT NULL COMMENT '接口编码',
    field_path      VARCHAR(256) NOT NULL COMMENT '字段路径',
    total_count     INT          NOT NULL COMMENT '样本总数（对于数组字段=元素总数）',
    null_count      INT          NOT NULL COMMENT '空值数量（null或空字符串）',
    null_rate       DECIMAL(6,4) NOT NULL COMMENT '空值率 = null_count/total_count',
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_date_api_field (stat_date, api_code, field_path),
    INDEX idx_api_date (api_code, stat_date)
) COMMENT '字段空值率统计结果表';

-- 统计任务执行日志表
CREATE TABLE IF NOT EXISTS t_stat_task_log (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    stat_date       DATE         NOT NULL COMMENT '统计日期',
    api_code        VARCHAR(128) COMMENT '接口编码，NULL表示全量',
    task_status     TINYINT      NOT NULL COMMENT '0-待执行 1-执行中 2-成功 3-失败',
    total_records   INT          DEFAULT 0 COMMENT '处理总记录数',
    processed_count INT          DEFAULT 0 COMMENT '已处理数',
    error_count     INT          DEFAULT 0 COMMENT '异常记录数',
    start_time      DATETIME     COMMENT '任务开始时间',
    end_time        DATETIME     COMMENT '任务结束时间',
    error_msg       TEXT         COMMENT '异常信息',
    INDEX idx_stat_date (stat_date)
) COMMENT '统计任务执行日志表';
