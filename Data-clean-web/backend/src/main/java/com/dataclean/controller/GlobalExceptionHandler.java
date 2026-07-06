package com.dataclean.controller;

import com.dataclean.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.io.IOException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({
            IllegalArgumentException.class,
            IllegalStateException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public org.springframework.http.ResponseEntity<ApiResponse<String>> handleBadRequest(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, "BAD_REQUEST", friendlyMessage(ex));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<String>> handleMaxUpload(MaxUploadSizeExceededException ex) {
        return build(HttpStatus.BAD_REQUEST, "UPLOAD_TOO_LARGE", "文件过大，请上传 50MB 以内的 Excel / CSV / TXT 文件");
    }

    @ExceptionHandler(IOException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<String>> handleIo(IOException ex) {
        log.warn("文件处理异常", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "FILE_IO_ERROR", "文件读写失败，请检查文件是否被占用或上传目录是否可写");
    }

    @ExceptionHandler(Exception.class)
    public org.springframework.http.ResponseEntity<ApiResponse<String>> handle(Exception ex) {
        log.error("系统异常", ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "SYSTEM_ERROR", "系统处理失败，请稍后重试或查看后端日志");
    }

    private org.springframework.http.ResponseEntity<ApiResponse<String>> build(HttpStatus status, String errorCode, String message) {
        return org.springframework.http.ResponseEntity.status(status)
                .body(ApiResponse.fail(status.value(), errorCode, message));
    }

    private String friendlyMessage(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.trim().isEmpty()) {
            return "请求参数不正确，请检查后重试";
        }
        return message;
    }
}
