package com.syb.gateway.controller;

/**
 * 手动触发统计请求
 */
public class StatTriggerRequest {

    /** 统计日期，格式 yyyy-MM-dd，可选，不传默认昨天 */
    private String statDate;

    /** 接口编码，可选，不传则全量 */
    private String apiCode;

    public StatTriggerRequest() {
    }

    public String getStatDate() {
        return statDate;
    }

    public void setStatDate(String statDate) {
        this.statDate = statDate;
    }

    public String getApiCode() {
        return apiCode;
    }

    public void setApiCode(String apiCode) {
        this.apiCode = apiCode;
    }
}
