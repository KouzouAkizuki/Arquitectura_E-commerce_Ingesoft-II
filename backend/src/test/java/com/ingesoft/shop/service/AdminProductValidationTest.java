package com.ingesoft.shop.service;

import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class AdminProductValidationTest {

    private static final String PRODUCT_ID = "00000000-0000-0000-0000-000000000102";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String adminToken;

    @BeforeEach
    void loginAdmin() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@demo.com\",\"password\":\"Admin123!\"}"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        adminToken = objectMapper.readTree(body).get("token").asText();
    }

    @Test
    @DisplayName("F3-1: POST con payload invalido responde 400 VALIDATION_ERROR con los campos")
    void create_payloadInvalido_responde400Validacion() throws Exception {
        mockMvc.perform(post("/api/admin/products")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"","description":"Teclado 60%","price":-1,"stock":-5}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("F3-1: PUT con payload invalido responde 400 VALIDATION_ERROR")
    void update_payloadInvalido_responde400Validacion() throws Exception {
        mockMvc.perform(put("/api/admin/products/" + PRODUCT_ID)
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Teclado","description":"","price":0,"stock":3}"""))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("F3-1: JSON malformado responde 400 VALIDATION_ERROR")
    void create_jsonMalformado_responde400Validacion() throws Exception {
        mockMvc.perform(post("/api/admin/products")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Teclado\","))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("F3-1: PATCH de stock negativo responde 400 VALIDATION_ERROR")
    void adjustStock_stockNegativo_responde400Validacion() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/admin/products/" + PRODUCT_ID + "/stock")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stock\":-1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("F3-1: payload valido sigue creando el producto (201)")
    void create_payloadValido_responde201() throws Exception {
        mockMvc.perform(post("/api/admin/products")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name":"Producto F3","description":"Creado por el test de validacion",
                         "price":99900.00,"stock":7}"""))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Producto F3"))
            .andExpect(jsonPath("$.price").value(99900.00))
            .andExpect(jsonPath("$.stock").value(7));
    }
}
