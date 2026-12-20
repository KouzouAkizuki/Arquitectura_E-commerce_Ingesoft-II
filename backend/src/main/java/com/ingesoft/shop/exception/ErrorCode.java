package com.ingesoft.shop.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT),  /** 409: el email ya existe. */
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED),   /** 401: credenciales invalidas en el login. */
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND),        /** 404: el producto no existe o esta desactivado. */
    INSUFFICIENT_STOCK(HttpStatus.CONFLICT),        /** 409: stock insuficiente (carrito o checkout). */
    CART_EMPTY(HttpStatus.CONFLICT),                /** 409: intento de checkout con el carrito vacio. */
    PAYMENT_DECLINED(HttpStatus.PAYMENT_REQUIRED),  /** 402: la pasarela rechazo el pago (orden queda PENDING). */
    INVALID_PAYMENT_DATA(HttpStatus.BAD_REQUEST),   /** 400: los datos de pago del cliente son invalidos. */
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND),          /** 404: la orden no existe o no es del usuario autenticado. */
    FORBIDDEN(HttpStatus.FORBIDDEN),                /** 403: el usuario autenticado no tiene el rol requerido. */
    ORDER_STATUS_INVALID(HttpStatus.CONFLICT),      /** 409: transicion de estado de orden no permitida. */
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED),          /** 401: falta el token JWT o no es valido. */
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST),       /** 400: validacion de entrada fallida. */
    NOT_FOUND(HttpStatus.NOT_FOUND),                /** 404: la ruta no existe. */
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED), /** 405: metodo HTTP no permitido sobre la ruta. */
    USER_NOT_FOUND(HttpStatus.NOT_FOUND),           /** 404: el usuario autenticado no existe en el sistema. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR); /** 500: fallo no controlado. */

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status) {
        this(status, defaultMessage(status));
    }

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }

    private static String defaultMessage(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "Recurso no encontrado";
            case CONFLICT -> "Conflicto con el estado actual del recurso";
            case UNAUTHORIZED -> "No autenticado";
            case FORBIDDEN -> "Acceso denegado";
            case BAD_REQUEST -> "Datos de la peticion invalidos";
            case PAYMENT_REQUIRED -> "Pago requerido";
            default -> "Error interno del servidor";
        };
    }
}
