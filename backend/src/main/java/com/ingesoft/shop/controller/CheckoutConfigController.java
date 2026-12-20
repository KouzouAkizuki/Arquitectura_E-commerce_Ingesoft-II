package com.ingesoft.shop.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ingesoft.shop.dto.response.CheckoutConfigResponse;
import com.ingesoft.shop.service.ICheckoutService;

/**
 * Configuracion publica del checkout.
 */
@RestController
@RequestMapping("/api/checkout")
public class CheckoutConfigController {

    private static final String CURRENCY = "COP";

    private final ICheckoutService checkoutService;

    public CheckoutConfigController(ICheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @GetMapping("/config")
    public CheckoutConfigResponse config() {
        return new CheckoutConfigResponse(checkoutService.getShippingFee(), CURRENCY);
    }
}
