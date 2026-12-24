package com.ingesoft.shop.enums;

/**
 * Estados de una orden. Las transiciones válidas las decide
 * {@code OrderAdminServiceImpl.validateTransition} (fuente canónica).
 */
public enum OrderStatus {

    PENDING,
    PAID,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
