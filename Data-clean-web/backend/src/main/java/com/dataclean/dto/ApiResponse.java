package com.dataclean.dto;

public class ApiResponse<T> {
    private int code;
    private String errorCode;
    private String message;
    private T data;

    public ApiResponse() {}

    public ApiResponse(int code, String message, T data) {
        this(code, null, message, data);
    }

    public ApiResponse(int code, String errorCode, String message, T data) {
        this.code = code;
        this.errorCode = errorCode;
        this.message = message;
        this.data = data;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<T>(200, "success", data);
    }

    public static <T> ApiResponse<T> fail(String message) {
        return new ApiResponse<T>(500, "SYSTEM_ERROR", message, null);
    }

    public static <T> ApiResponse<T> fail(int code, String message) {
        return new ApiResponse<T>(code, null, message, null);
    }

    public static <T> ApiResponse<T> fail(int code, String errorCode, String message) {
        return new ApiResponse<T>(code, errorCode, message, null);
    }

    public int getCode() { return code; }
    public void setCode(int code) { this.code = code; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
}
