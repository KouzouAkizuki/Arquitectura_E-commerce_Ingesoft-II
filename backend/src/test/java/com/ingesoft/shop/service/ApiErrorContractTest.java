package com.ingesoft.shop.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contrato del cuerpo de error {@code ApiError}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class ApiErrorContractTest {

    private static final String UNAUTHORIZED_MESSAGE = "No autenticado: falta el token JWT o no es valido.";
    private static final String FORBIDDEN_MESSAGE = "Acceso denegado: falta un rol requerido.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("F4-2: 401 sin token responde ApiError con la estructura completa")
    void sinToken_401EstructuraApiError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/cart"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andReturn();

        assertApiErrorStructure(result, 401, "UNAUTHORIZED", UNAUTHORIZED_MESSAGE);
    }

    @Test
    @DisplayName("F4-2: 401 con token invalido responde el mismo ApiError que sin token")
    void tokenInvalido_401MismoCuerpoQueSinToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/cart")
                .header("Authorization", "Bearer token-invalido"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
            .andReturn();

        assertApiErrorStructure(result, 401, "UNAUTHORIZED", UNAUTHORIZED_MESSAGE);
    }

    @Test
    @DisplayName("F4-2: 403 con rol insuficiente responde ApiError con la estructura completa")
    void rolInsuficiente_403EstructuraApiError() throws Exception {
        String userToken = login("user@demo.com", "User123!");

        MvcResult result = mockMvc.perform(get("/api/admin/products")
                .header("Authorization", "Bearer " + userToken))
            .andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
            .andExpect(jsonPath("$.message").isNotEmpty())
            .andReturn();

        assertApiErrorStructure(result, 403, "FORBIDDEN", FORBIDDEN_MESSAGE);
    }

    @Test
    @DisplayName("F4-2: el 403 de la cadena de filtros y el 400 de validacion comparten estructura")
    void forbiddenYBadRequest_compartenEstructura() throws Exception {
        String userToken = login("user@demo.com", "User123!");

        MvcResult forbidden = mockMvc.perform(patch("/api/admin/orders/00000000-0000-0000-0000-000000000001/status")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"SHIPPED\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"))
            .andReturn();
        assertApiErrorStructure(forbidden, 403, "FORBIDDEN", FORBIDDEN_MESSAGE);

        MvcResult badRequest = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"no-es-un-email\",\"password\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andReturn();
        assertApiErrorStructure(badRequest, 400, "VALIDATION_ERROR", null);
    }

    private void assertApiErrorStructure(MvcResult result, int expectedStatus, String expectedCode,
            String expectedMessage) throws Exception {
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
        if (expectedMessage != null) {
            assertThat(json.get("message").asText()).isEqualTo(expectedMessage);
        }
        assertThat(Instant.parse(json.get("timestamp").asText())).isNotNull();
    }

    private String login(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body).get("token").asText();
    }
}