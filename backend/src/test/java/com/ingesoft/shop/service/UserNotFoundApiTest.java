package com.ingesoft.shop.service;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Contrato de API para el código.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class UserNotFoundApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("F2-3: GET /api/cart con usuario inexistente responde 404 USER_NOT_FOUND")
    void cart_usuarioEliminado_responde404UserNotFound() throws Exception {
        String email = "fantasma-" + UUID.randomUUID() + "@demo.com";

        mockMvc.perform(get("/api/cart")
                .with(user(email).roles("USER")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"))
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("F2-3: GET /api/orders/mine con usuario inexistente responde 404 USER_NOT_FOUND")
    void orders_usuarioEliminado_responde404UserNotFound() throws Exception {
        String email = "fantasma-" + UUID.randomUUID() + "@demo.com";

        mockMvc.perform(get("/api/orders/mine")
                .with(user(email).roles("USER")))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }
}