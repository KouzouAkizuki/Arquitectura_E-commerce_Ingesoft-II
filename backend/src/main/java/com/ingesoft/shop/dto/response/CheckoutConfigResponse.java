package com.ingesoft.shop.dto.response;

import java.math.BigDecimal;

/**
 * Configuracion publica del checkout (GET /api/checkout/config).
 */
public record CheckoutConfigResponse(BigDecimal shippingFee, String currency) {
}
