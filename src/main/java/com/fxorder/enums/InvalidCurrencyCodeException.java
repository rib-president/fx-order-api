package com.fxorder.enums;

/**
 * 지원하지 않는 통화 코드. 메시지가 그대로 응답에 나가므로 내부 정보를 담지 않는다.
 */
public class InvalidCurrencyCodeException extends IllegalArgumentException {

    public InvalidCurrencyCodeException(String code) {
        super("지원하지 않는 통화 코드입니다: " + code);
    }
}
