package com.syb.gateway.model;

/**
 * 网关统一响应包装
 */
public class GatewayResponse<T> {

    private String code;
    private String message;
    private T data;

    public GatewayResponse() {
    }

    public GatewayResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 成功响应
     */
    public static <T> GatewayResponse<T> success(T data) {
        return new GatewayResponse<>("200", "success", data);
    }

    /**
     * 错误响应
     */
    public static <T> GatewayResponse<T> error(String code, String message) {
        return new GatewayResponse<>(code, message, null);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
