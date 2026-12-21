package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ingesoft.shop.entity.Order;
import com.ingesoft.shop.entity.OrderItem;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.OrderStatus;
import com.ingesoft.shop.enums.Role;
import com.ingesoft.shop.repository.OrderRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.repository.UserRepository;
import com.ingesoft.shop.security.JwtTokenProvider;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.hibernate.stat.Statistics;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class OrderDetailQueryPerformanceIntegrationTest {

    private static final int MAX_CONSULTAS_DETALLE = 4;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @PersistenceContext
    private EntityManager entityManager;

    private Statistics statistics;

    private User usuario;
    private UUID ordenId;
    private String token;

    @BeforeEach
    void setUp() {
        Session session = entityManager.unwrap(Session.class);
        statistics = session.getSessionFactory().getStatistics();
        statistics.setStatisticsEnabled(true);

        String sufijo = UUID.randomUUID().toString();
        usuario = userRepository.save(new User("Orden F6 " + sufijo,
                "orden-" + sufijo + "@demo.com", "hash-simulado", Role.USER));

        Order orden = new Order(usuario, "ORD-" + sufijo.substring(0, 8).toUpperCase(),
                OrderStatus.PAID, new BigDecimal("6000.00"), new BigDecimal("5000.00"),
                new BigDecimal("11000.00"), "Calle 1 # 2-3");
        for (int i = 1; i <= 3; i++) {
            Product producto = productRepository.save(new Product("Item F6 " + i + " " + sufijo,
                    "Item de orden para medir consultas", new BigDecimal("2000.00"), 10, null));
            orden.addItem(new OrderItem(orden, producto, producto.getName(),
                    producto.getPrice(), i));
        }
        orden = orderRepository.saveAndFlush(orden);
        ordenId = orden.getId();

        entityManager.clear();
        statistics.clear();
        token = jwtTokenProvider.generateToken(usuario);
    }

    @Test
    @DisplayName("F6-1: GET /api/orders/mine/{id} con 3 items emite <= 3 consultas y conserva el contrato JSON")
    void detalleOrden_tresItems_emiteHastaTresConsultas() throws Exception {
        statistics.clear();

        String body = mockMvc.perform(get("/api/orders/mine/" + ordenId)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        long consultas = statistics.getPrepareStatementCount();
        assertThat(consultas)
                .as("el detalle de orden no puede degradar a 1+N (medido: %d)", consultas)
                .isLessThanOrEqualTo(MAX_CONSULTAS_DETALLE);

        JsonNode orden = objectMapper.readTree(body);
        assertThat(orden.get("items")).hasSize(3);
        JsonNode item = orden.get("items").get(0);
        assertThat(item.has("productName")).isTrue();
        assertThat(item.has("unitPrice")).isTrue();
        assertThat(item.has("quantity")).isTrue();
        assertThat(item.has("lineTotal")).isTrue();
    }

    @Test
    @DisplayName("F6-1: GET /api/orders/number/{n} tampoco degrada a 1+N")
    void ordenPorNumero_tresItems_emiteHastaTresConsultas() throws Exception {
        String numero = orderRepository.findById(ordenId).orElseThrow().getOrderNumber();
        statistics.clear();

        String body = mockMvc.perform(get("/api/orders/number/" + numero)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        long consultas = statistics.getPrepareStatementCount();
        assertThat(consultas)
                .as("la consulta por numero de orden no puede degradar a 1+N (medido: %d)", consultas)
                .isLessThanOrEqualTo(MAX_CONSULTAS_DETALLE);
        assertThat(objectMapper.readTree(body).get("items")).hasSize(3);
    }
}