package com.syb.gateway.extractor;

/**
 * JSON字段出现记录
 */
public class FieldOccurrence {

    /** 字段路径，如 "data.items[].productName" */
    private String fieldPath;

    /** 字段值是否为空（null或空字符串） */
    private boolean nullValue;

    /** 数组嵌套深度（0=非数组字段，1+=在数组内） */
    private int arrayDepth;

    /** 字段类型推断：STRING, NUMBER, BOOLEAN, OBJECT, ARRAY, NULL */
    private String fieldType;

    public FieldOccurrence() {
    }

    public FieldOccurrence(String fieldPath, boolean nullValue, int arrayDepth, String fieldType) {
        this.fieldPath = fieldPath;
        this.nullValue = nullValue;
        this.arrayDepth = arrayDepth;
        this.fieldType = fieldType;
    }

    public String getFieldPath() {
        return fieldPath;
    }

    public void setFieldPath(String fieldPath) {
        this.fieldPath = fieldPath;
    }

    public boolean isNullValue() {
        return nullValue;
    }

    public void setNullValue(boolean nullValue) {
        this.nullValue = nullValue;
    }

    public int getArrayDepth() {
        return arrayDepth;
    }

    public void setArrayDepth(int arrayDepth) {
        this.arrayDepth = arrayDepth;
    }

    public String getFieldType() {
        return fieldType;
    }

    public void setFieldType(String fieldType) {
        this.fieldType = fieldType;
    }

    /**
     * 创建Builder
     */
    public static FieldOccurrenceBuilder builder() {
        return new FieldOccurrenceBuilder();
    }

    /**
     * Builder模式
     */
    public static class FieldOccurrenceBuilder {
        private String fieldPath;
        private boolean nullValue;
        private int arrayDepth;
        private String fieldType;

        public FieldOccurrenceBuilder fieldPath(String fieldPath) {
            this.fieldPath = fieldPath;
            return this;
        }

        public FieldOccurrenceBuilder nullValue(boolean nullValue) {
            this.nullValue = nullValue;
            return this;
        }

        public FieldOccurrenceBuilder arrayDepth(int arrayDepth) {
            this.arrayDepth = arrayDepth;
            return this;
        }

        public FieldOccurrenceBuilder fieldType(String fieldType) {
            this.fieldType = fieldType;
            return this;
        }

        public FieldOccurrence build() {
            return new FieldOccurrence(fieldPath, nullValue, arrayDepth, fieldType);
        }
    }

    @Override
    public String toString() {
        return "FieldOccurrence{" +
                "fieldPath='" + fieldPath + '\'' +
                ", nullValue=" + nullValue +
                ", arrayDepth=" + arrayDepth +
                ", fieldType='" + fieldType + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FieldOccurrence that = (FieldOccurrence) o;
        return nullValue == that.nullValue &&
                arrayDepth == that.arrayDepth &&
                java.util.Objects.equals(fieldPath, that.fieldPath) &&
                java.util.Objects.equals(fieldType, that.fieldType);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(fieldPath, nullValue, arrayDepth, fieldType);
    }
}
