package com.ingesoft.shop.service;

import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato 404 una ruta inexistente responde el
 * documentado en, no el 404 HTML por defecto de Spring.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class NotFoundErrorContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("F4-1: ruta inexistente bajo /api responde 404 ApiError con code NOT_FOUND")
    void rutaInexistente_404ApiError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/ruta-inexistente"))
            .andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("F4-1: el 404 de ruta inexistente incluye el metodo y la URL en el mensaje")
    void rutaInexistente_mensajeIncluyeMetodoYUrl() throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/ruta-inexistente"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(json.get("message").asText()).contains("DELETE").contains("/api/ruta-inexistente");
    }

    @Test
    @DisplayName("F4-1: metodo no permitido sobre ruta existente responde 405 METHOD_NOT_ALLOWED (sin regresion)")
    void metodoNoPermitido_405SinRegresion() throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/products/00000000-0000-0000-0000-000000000101"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.status").value(405))
            .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
            .andReturn();

        assertApiErrorStructure(result, 405, "METHOD_NOT_ALLOWED");
    }

    @Test
    @DisplayName("F4-1: ruta valida del catalogo (GET /api/products) no sufre regresion por el contrato 404")
    void rutaValida_catalogoSinRegresion() throws Exception {
        mockMvc.perform(get("/api/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    @DisplayName("F4-1: ruta valida de solo lectura sigue respondiendo 200 (GET /api/checkout/config)")
    void rutaValida_checkoutConfigSinRegresion() throws Exception {
        mockMvc.perform(get("/api/checkout/config"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shippingFee").isNumber());
    }

    @Test
    @DisplayName("F4-1: la raiz de la API (/api) tampoco tiene handler y responde 404 ApiError")
    void raizApi_404ApiError() throws Exception {
        MvcResult result = mockMvc.perform(put("/api"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("F4-1: /api/ruta-inexistente con PUT tampoco tiene handler (404 ApiError)")
    void putARutaInexistente_404ApiError() throws Exception {
        MvcResult result = mockMvc.perform(put("/api/ruta-inexistente"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("F4-1: post sin body a ruta inexistente responde 404 (no 500)")
    void postARutaInexistente_404() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/no-existe")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"cualquiera\":1}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND");
    }

    private void assertApiErrorStructure(MvcResult result, int expectedStatus, String expectedCode)
            throws Exception {
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode json = objectMapper.readTree(body);

        assertThat(json.size()).isEqualTo(4);
        assertThat(json.has("status")).isTrue();
        assertThat(json.has("code")).isTrue();
        assertThat(json.has("message")).isTrue();
        assertThat(json.has("timestamp")).isTrue();
        assertThat(json.get("status").asInt()).isEqualTo(expectedStatus);
        assertThat(json.get("code").asText()).isEqualTo(expectedCode);
        assertThat(json.get("message").asText()).isNotEmpty();
        assertThat(result.getResponse().getContentType()).contains(MediaType.APPLICATION_JSON_VALUE);
        assertThat(java.time.Instant.parse(json.get("timestamp").asText())).isNotNull();
    }

    @Test
    @DisplayName("F4-1: PATCH a ruta inexistente responde 404 ApiError")
    void patchARutaInexistente_404ApiError() throws Exception {
        MvcResult result = mockMvc.perform(patch("/api/ruta-inexistente")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND");
    }
}