package com.fxorder.config.advisor;

import com.fxorder.dto.ApiResponse;
import com.fxorder.enums.InvalidCurrencyCodeException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@RestControllerAdvice(basePackages = "com.fxorder")
public class ApiResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return !ApiResponse.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        return ApiResponse.ok(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Object> handleIllegalArgumentException(IllegalArgumentException e) {
        // 예외 메시지가 그대로 응답에 나가므로, 던지는 쪽은 사용자에게 보여도 되는 문구만 넣는다
        return ApiResponse.error(HttpStatus.BAD_REQUEST.name(), e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ApiResponse<Object> handleNotReadableException(HttpMessageNotReadableException e,
                                                          HttpServletResponse response) {
        // JSON 본문의 통화 코드 오류는 이 예외에 감싸여 온다. 그 밖의 읽기 실패는 기존대로 500
        if (e.getMostSpecificCause() instanceof InvalidCurrencyCodeException cause) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            return handleIllegalArgumentException(cause);
        }
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        return handleGlobalException(e);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiResponse<Object> handleTypeMismatchException(MethodArgumentTypeMismatchException e) {
        return ApiResponse.error(HttpStatus.BAD_REQUEST.name(), "요청 값의 형식이 올바르지 않습니다: " + e.getName());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiResponse<Object> handleGlobalException(Exception e) {
        return ApiResponse.error(HttpStatus.INTERNAL_SERVER_ERROR.name(), "서버 내부 오류가 발생했습니다.");
    }
}
