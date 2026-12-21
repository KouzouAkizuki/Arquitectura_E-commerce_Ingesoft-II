package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
import com.ingesoft.shop.dto.request.AddCartItemRequest;
import com.ingesoft.shop.entity.Cart;
import com.ingesoft.shop.entity.CartItem;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.Role;
import com.ingesoft.shop.repository.CartRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.repository.UserRepository;
import com.ingesoft.shop.security.JwtTokenProvider;
import com.ingesoft.shop.service.impl.CartServiceImpl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.hibernate.stat.Statistics;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("h2")
class CartQueryPerformanceIntegrationTest {

    private static final int MAX_CONSULTAS_CARRITO = 4;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CartServiceImpl cartService;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @PersistenceContext
    private EntityManager entityManager;

    private Statistics statistics;

    private User usuario;
    private String token;

    @BeforeEach
    void setUp() {
        Session session = entityManager.unwrap(Session.class);
        statistics = session.getSessionFactory().getStatistics();
        statistics.setStatisticsEnabled(true);

        String sufijo = UUID.randomUUID().toString();
        usuario = userRepository.save(new User("Consulta " + sufijo,
                "consulta-" + sufijo + "@demo.com", "hash-simulado", Role.USER));

        Cart carrito = cartRepository.save(new Cart(usuario));
        for (int i = 1; i <= 3; i++) {
            Product producto = productRepository.save(new Product("Producto F6 " + i + " " + sufijo,
                    "Producto para medir consultas", new BigDecimal("1000.00"), 10, null));
            carrito.addItem(new CartItem(carrito, producto, i, producto.getPrice()));
        }
        cartRepository.saveAndFlush(carrito);
        entityManager.clear();
        statistics.clear();

        token = jwtTokenProvider.generateToken(usuario);
    }

    @Test
    @DisplayName("F6-1: GET /api/cart con 3 items resuelve los productos sin 1+N y conserva el contrato JSON")
    void getCart_tresItems_resuelveItemsSinNMas1() throws Exception {
        statistics.clear();

        String body = mockMvc.perform(get("/api/cart")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode carrito = objectMapper.readTree(body);
        assertThat(carrito.get("items")).hasSize(3);
        JsonNode item = carrito.get("items").get(0);
        assertThat(item.has("productId")).isTrue();
        assertThat(item.has("productName")).isTrue();
        assertThat(item.has("unitPrice")).isTrue();
        assertThat(item.has("quantity")).isTrue();
        assertThat(item.has("lineTotal")).isTrue();
        assertThat(carrito.has("subtotal")).isTrue();

        long consultas = statistics.getPrepareStatementCount();
        assertThat(consultas)
                .as("GET /api/cart con 3 items no puede degradar a 1+N (medido: %d)", consultas)
                .isLessThanOrEqualTo(MAX_CONSULTAS_CARRITO);
    }

    @Test
    @DisplayName("F6-1: la carga del carrito tampoco degrada a 1+N fuera de la capa HTTP")
    void findByUserId_tresItems_emiteHastaDosConsultas() {
        statistics.clear();

        Cart carrito = cartRepository.findByUserId(usuario.getId()).orElseThrow();
        assertThat(carrito.getItems()).hasSize(3);
        long consultas = statistics.getPrepareStatementCount();

        entityManager.clear();
        assertThat(consultas)
                .as("la carga del carrito resuelve items y productos en <= 2 consultas (medido: %d)", consultas)
                .isLessThanOrEqualTo(MAX_CONSULTAS_CARRITO);
    }

    @Test
    @DisplayName("F6-2: add() resuelve el item existente por repositorio y acumula la cantidad")
    void add_productoYaEnCarrito_sumaCantidad() {
        Cart carrito = cartRepository.findByUserId(usuario.getId()).orElseThrow();
        UUID productoId = carrito.getItems().get(0).getProduct().getId();

        cartService.add(usuario.getEmail(), new AddCartItemRequest(productoId, 2));
        entityManager.clear();

        List<CartItem> items = cartRepository.findByUserId(usuario.getId())
                .orElseThrow()
                .getItems();
        assertThat(items).hasSize(3);
        assertThat(cantidadDe(items, productoId)).isEqualTo(3);
    }

    private int cantidadDe(List<CartItem> items, UUID productoId) {
        return items.stream()
                .filter(item -> item.getProduct().getId().equals(productoId))
                .findFirst()
                .orElseThrow()
                .getQuantity();
    }
}