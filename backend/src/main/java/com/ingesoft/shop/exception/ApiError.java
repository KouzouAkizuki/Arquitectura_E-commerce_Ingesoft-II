package com.ingesoft.shop.exception;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(int status, String code, String message, String timestamp,
        String declinedOrderNumber) {

    public ApiError(int status, String code, String message, String timestamp) {
        this(status, code, message, timestamp, null);
    }

    public static ApiError of(ErrorCode errorCode, String message) {
        return new ApiError(errorCode.getStatus().value(), errorCode.name(), message,
                Instant.now().toString());
    }
}
