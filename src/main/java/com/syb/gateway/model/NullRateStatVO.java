package com.syb.gateway.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * 空值率统计结果视图对象
 */
public class NullRateStatVO {

    private String apiCode;
    private List<DailyStatVO> records;

    public NullRateStatVO() {
    }

    public String getApiCode() {
        return apiCode;
    }

    public void setApiCode(String apiCode) {
        this.apiCode = apiCode;
    }

    public List<DailyStatVO> getRecords() {
        return records;
    }

    public void setRecords(List<DailyStatVO> records) {
        this.records = records;
    }

    /**
     * 每日统计视图
     */
    public static class DailyStatVO {

        private String statDate;
        private List<FieldStatVO> fields;

        public DailyStatVO() {
        }

        public String getStatDate() {
            return statDate;
        }

        public void setStatDate(String statDate) {
            this.statDate = statDate;
        }

        public List<FieldStatVO> getFields() {
            return fields;
        }

        public void setFields(List<FieldStatVO> fields) {
            this.fields = fields;
        }
    }

    /**
     * 字段统计视图
     */
    public static class FieldStatVO {

        private String fieldPath;
        private Integer totalCount;
        private Integer nullCount;
        private BigDecimal nullRate;

        public FieldStatVO() {
        }

        public String getFieldPath() {
            return fieldPath;
        }

        public void setFieldPath(String fieldPath) {
            this.fieldPath = fieldPath;
        }

        public Integer getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Integer totalCount) {
            this.totalCount = totalCount;
        }

        public Integer getNullCount() {
            return nullCount;
        }

        public void setNullCount(Integer nullCount) {
            this.nullCount = nullCount;
        }

        public BigDecimal getNullRate() {
            return nullRate;
        }

        public void setNullRate(BigDecimal nullRate) {
            this.nullRate = nullRate;
        }
    }
}
