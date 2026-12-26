package com.myagent.auth;

import cn.dev33.satoken.exception.NotLoginException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * 把 Sa-Token 的未登录异常转成统一的 401 响应。
 */
@RestControllerAdvice
public class AuthExceptionHandler {

    /**
     * 未登录、令牌无效或会话已失效时返回中文错误。
     *
     * @param ex Sa-Token 未登录异常
     * @return HTTP 401 和错误说明
     */
    @ExceptionHandler(NotLoginException.class)
    public ResponseEntity<Map<String, String>> handleNotLogin(NotLoginException ex) {
        // 不把框架内部原因暴露给调用方，统一提示未登录或会话失效。
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "未登录或会话已失效"));
    }
}
