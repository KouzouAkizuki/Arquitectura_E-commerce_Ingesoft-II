package com.ingesoft.shop.exception;

public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    private final String declinedOrderNumber;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
        this.declinedOrderNumber = null;
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
        this.declinedOrderNumber = null;
    }

    public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.declinedOrderNumber = null;
    }

    public BusinessException(ErrorCode errorCode, String message, String declinedOrderNumber) {
        super(message);
        this.errorCode = errorCode;
        this.declinedOrderNumber = declinedOrderNumber;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public String getDeclinedOrderNumber() {
        return declinedOrderNumber;
    }
}
