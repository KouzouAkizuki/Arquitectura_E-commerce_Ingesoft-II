package com.ingesoft.shop.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class CheckoutConfigApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("F3-3: GET /api/checkout/config responde 200 con shippingFee y currency sin token")
    void getConfig_sinAutenticacion_responde200ConConfig() throws Exception {
        String body = mockMvc.perform(get("/api/checkout/config"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shippingFee").isNumber())
            .andExpect(jsonPath("$.currency").value("COP"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode config = objectMapper.readTree(body);
        assertThat(config.get("shippingFee").decimalValue())
                .isEqualByComparingTo(new BigDecimal("5000.00"));
    }
}
