package com.ingesoft.shop.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;


import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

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
 * Contrato del cuerpo de error {@code ApiError}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class ApiErrorContractTest {

    private static final String UNAUTHORIZED_MESSAGE = "No autenticado: falta el token JWT o no es valido.";
    private static final String FORBIDDEN_MESSAGE = "Acceso denegado: falta un rol requerido.";
    private static final String TECLADO = "00000000-0000-0000-0000-000000000102";
    private static final String LAPTOP = "00000000-0000-0000-0000-000000000101";
    private static final String CARD_APPROVED = "4242424242424242";
    private static final String CARD_DECLINED = "4000000000000002";

    /** Stock sembrado de LAPTOP y TECLADO (V2__seed.sql), usado por la restauracion. */
    private static final int STOCK_SEED_LAPTOP = 10;
    private static final int STOCK_SEED_TECLADO = 25;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @AfterEach
    void restaurarStockSembrado() throws Exception {
        String adminToken;
        try {
            adminToken = login("admin@demo.com", "Admin123!");
        } catch (Exception e) {
            // Si el login admin falla no se puede restaurar: se propaga para que
            // la contaminacion no pase inadvertida.
            throw new IllegalStateException("No fue posible obtener token admin para restaurar stock", e);
        }
        ajustarStock(adminToken, LAPTOP, STOCK_SEED_LAPTOP);
        ajustarStock(adminToken, TECLADO, STOCK_SEED_TECLADO);
    }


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

    @Test
    @DisplayName("F7-5: 404 sobre ruta inexistente responde ApiError NOT_FOUND (caso minimo del plan)")
    void rutaInexistente_404ApiError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/ruta-que-no-existe"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "NOT_FOUND", null);
    }

    @Test
    @DisplayName("F7-5: 405 sobre metodo no permitido responde ApiError METHOD_NOT_ALLOWED (caso minimo)")
    void metodoNoPermitido_405ApiError() throws Exception {
        MvcResult result = mockMvc.perform(delete("/api/products/" + TECLADO))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.status").value(405))
            .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
            .andReturn();

        assertApiErrorStructure(result, 405, "METHOD_NOT_ALLOWED", null);
    }

    @Test
    @DisplayName("F7-5: JSON malformado en el cuerpo responde 400 VALIDATION_ERROR (caso minimo)")
    void jsonMalformado_400ValidationError() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": sin-cerrar}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andReturn();

        assertApiErrorStructure(result, 400, "VALIDATION_ERROR", null);
    }

    @Test
    @DisplayName("F7-5: path variable con tipo incorrecto responde 400 VALIDATION_ERROR (caso minimo)")
    void pathVariableTipoIncorrecto_400ValidationError() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/products/uuid-que-no-es-uuid"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andReturn();

        assertApiErrorStructure(result, 400, "VALIDATION_ERROR", null);
    }

    @Test
    @DisplayName("F7-5: credenciales invalidas en el login responden 401 INVALID_CREDENTIALS")
    void loginCredencialesInvalidas_401InvalidCredentials() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"user@demo.com\",\"password\":\"ClaveErronea1!\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andReturn();

        assertApiErrorStructure(result, 401, "INVALID_CREDENTIALS", null);
    }

    @Test
    @DisplayName("F7-5: registro con email repetido responde 409 EMAIL_ALREADY_REGISTERED")
    void registerEmailRepetido_409EmailAlreadyRegistered() throws Exception {
        String email = "duplicado-" + UUID.randomUUID() + "@demo.com";
        String primerRegistro = "{\"name\":\"Duplicado\",\"email\":\"%s\",\"password\":\"Contraseña123\"}"
                .formatted(email);
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(primerRegistro))
            .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(primerRegistro))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"))
            .andReturn();

        assertApiErrorStructure(result, 409, "EMAIL_ALREADY_REGISTERED", null);
    }

    @Test
    @DisplayName("F7-5: agregar al carrito un producto inexistente responde 404 PRODUCT_NOT_FOUND")
    void carritoProductoInexistente_404ProductNotFound() throws Exception {
        String token = login("user@demo.com", "User123!");

        MvcResult result = mockMvc.perform(post("/api/cart/items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("PRODUCT_NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "PRODUCT_NOT_FOUND", null);
    }

    @Test
    @DisplayName("F7-5: agregar al carrito mas alla del stock responde 409 INSUFFICIENT_STOCK")
    void carritoStockInsuficiente_409InsufficientStock() throws Exception {
        String token = login("user@demo.com", "User123!");

        MvcResult result = mockMvc.perform(post("/api/cart/items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"" + TECLADO + "\",\"quantity\":99999}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
            .andReturn();

        assertApiErrorStructure(result, 409, "INSUFFICIENT_STOCK", null);
    }

    @Test
    @DisplayName("F7-5: checkout con carrito vacio responde 409 CART_EMPTY")
    void checkoutCarritoVacio_409CartEmpty() throws Exception {
        String token = registerAndLogin("Comprador Carrito Vacio");

        MvcResult result = checkout(token, CARD_APPROVED)
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.code").value("CART_EMPTY"))
            .andReturn();

        assertApiErrorStructure(result, 409, "CART_EMPTY", null);
    }

    @Test
    @DisplayName("F7-5: checkout con pago rechazado responde 402 PAYMENT_DECLINED")
    void checkoutPagoRechazado_402PaymentDeclined() throws Exception {
        String token = registerAndLogin("Comprador Rechazo F75");
        addToCart(token, TECLADO, 1);

        MvcResult result = checkout(token, CARD_DECLINED)
            .andExpect(status().isPaymentRequired())
            .andExpect(jsonPath("$.status").value(402))
            .andExpect(jsonPath("$.code").value("PAYMENT_DECLINED"))
            .andReturn();

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode json = objectMapper.readTree(body);
        assertThat(json.has("status")).isTrue();
        assertThat(json.has("code")).isTrue();
        assertThat(json.has("message")).isTrue();
        assertThat(json.has("timestamp")).isTrue();
        assertThat(json.has("declinedOrderNumber")).isTrue();
        assertThat(json.get("status").asInt()).isEqualTo(402);
        assertThat(json.get("code").asText()).isEqualTo("PAYMENT_DECLINED");
        assertThat(Instant.parse(json.get("timestamp").asText())).isNotNull();
    }

    @Test
    @DisplayName("F7-5: consulta de orden inexistente responde 404 ORDER_NOT_FOUND")
    void ordenInexistente_404OrderNotFound() throws Exception {
        String token = login("user@demo.com", "User123!");

        MvcResult result = mockMvc.perform(get("/api/orders/mine/" + UUID.randomUUID())
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"))
            .andReturn();

        assertApiErrorStructure(result, 404, "ORDER_NOT_FOUND", null);
    }

    @Test
    @DisplayName("F7-5: transicion de estado invalida responde 409 ORDER_STATUS_INVALID")
    void transicionEstadoInvalida_409OrderStatusInvalid() throws Exception {
        String token = registerAndLogin("Comprador Transicion");
        addToCart(token, LAPTOP, 1);
        checkout(token, CARD_APPROVED)
            .andExpect(status().isCreated());

        String adminToken = login("admin@demo.com", "Admin123!");
        String orderId = ultimaOrdenPaidDelComprador(adminToken);

        MvcResult result = mockMvc.perform(patch("/api/admin/orders/" + orderId + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DELIVERED\"}"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.code").value("ORDER_STATUS_INVALID"))
            .andReturn();

        assertApiErrorStructure(result, 409, "ORDER_STATUS_INVALID", null);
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

    private String registerAndLogin(String name) throws Exception {
        String email = "contrato-" + UUID.randomUUID() + "@demo.com";
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"%s\",\"email\":\"%s\",\"password\":\"Contraseña123\"}"
                        .formatted(name, email)))
            .andExpect(status().isCreated());
        return login(email, "Contraseña123");
    }

    private void addToCart(String token, String productId, int quantity) throws Exception {
        mockMvc.perform(post("/api/cart/items")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":\"%s\",\"quantity\":%d}".formatted(productId, quantity)))
            .andExpect(status().isOk());
    }

    private ResultActions checkout(String token, String cardNumber) throws Exception {
        return mockMvc.perform(post("/api/checkout")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"shippingAddress":"Calle 123 #45-67",
                         "payment":{"method":"TARJETA","cardNumber":"%s","cardholderName":"Comprador Demo"}}"""
                        .formatted(cardNumber)));
    }

    private String ultimaOrdenPaidDelComprador(String adminToken) throws Exception {
        String body = mockMvc.perform(get("/api/admin/orders")
                .header("Authorization", "Bearer " + adminToken)
                .param("status", "PAID")
                .param("size", "50"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode content = objectMapper.readTree(body).get("content");
        assertThat(content).isNotEmpty();
        return content.get(0).get("id").asText();
    }

    private void ajustarStock(String adminToken, String productId, int stock) throws Exception {
        mockMvc.perform(patch("/api/admin/products/" + productId + "/stock")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stock\":" + stock + "}"))
            .andExpect(status().isOk());
    }
}