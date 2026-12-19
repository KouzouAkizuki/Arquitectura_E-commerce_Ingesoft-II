package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.ingesoft.shop.dto.request.CheckoutRequest;
import com.ingesoft.shop.dto.request.PaymentData;
import com.ingesoft.shop.dto.request.UpdateOrderStatusRequest;
import com.ingesoft.shop.entity.Cart;
import com.ingesoft.shop.entity.CartItem;
import com.ingesoft.shop.entity.Order;
import com.ingesoft.shop.entity.OrderItem;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.OrderStatus;
import com.ingesoft.shop.enums.Role;
import com.ingesoft.shop.repository.CartRepository;
import com.ingesoft.shop.repository.OrderRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.repository.UserRepository;
import com.ingesoft.shop.service.impl.CheckoutServiceImpl;
import com.ingesoft.shop.service.impl.OrderAdminServiceImpl;

@SpringBootTest
@ActiveProfiles("h2")
class OrderAdminServiceConcurrencyTest {

    private static final int REPS = 10;

    @Autowired
    private CheckoutServiceImpl checkoutService;

    @Autowired
    private OrderAdminServiceImpl orderAdminService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private OrderRepository orderRepository;

    @RepeatedTest(REPS)
    @DisplayName("O-3: checkout concurrente con cancelacion deja el stock final coherente (sin lost update)")
    void checkoutConcurrente_conCancelacion_stockFinalCoherente() throws Exception {
        Fixture fixture = prepararFixture(3);

        CountDownLatch startLatch = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Void> checkoutFuture = executor.submit(() -> {
                await(startLatch);
                checkoutService.checkout(fixture.compradorEmail,
                        new CheckoutRequest("Calle 1 # 2-3",
                                new PaymentData("tarjeta", "4242424242424242", "Comprador Demo")));
                return null;
            });
            Future<Void> cancelFuture = executor.submit(() -> {
                await(startLatch);
                orderAdminService.updateStatus(fixture.ordenPagadaId,
                        new UpdateOrderStatusRequest(OrderStatus.CANCELLED));
                return null;
            });

            startLatch.countDown();
            checkoutFuture.get(10, TimeUnit.SECONDS);
            cancelFuture.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        int stockFinal = stockDe(fixture.productoId);
        assertThat(stockFinal)
                .as("stock final coherente tras checkout + cancelacion concurrente")
                .isEqualTo(fixture.stockInicial);
    }

    @Test
    @DisplayName("O-3: la restauracion de stock ocurre una sola vez por item de la orden cancelada")
    void cancelacionRestauraStockUnaSolaVez() {
        Fixture fixture = prepararFixture(5);

        orderAdminService.updateStatus(fixture.ordenPagadaId,
                new UpdateOrderStatusRequest(OrderStatus.CANCELLED));

        assertThat(stockDe(fixture.productoId)).isEqualTo(fixture.stockInicial + 2);
    }

    private Fixture prepararFixture(int stockInicial) {
        String sufijo = UUID.randomUUID().toString();
        User comprador = userRepository.save(new User("Comprador " + sufijo,
                "concurrency-" + sufijo + "@demo.com", "hash-simulado", Role.USER));
        Product producto = productRepository.save(new Product("Producto Conc " + sufijo,
                "Producto para prueba de concurrencia", new BigDecimal("1000.00"), stockInicial, null));

        Cart carrito = cartRepository.save(new Cart(comprador));
        carrito.addItem(new CartItem(carrito, producto, 2, producto.getPrice()));
        cartRepository.save(carrito);

        String ordenReferencia = "ORD-CANCEL-" + sufijo.substring(0, 8).toUpperCase();
        Order ordenPagada = new Order(comprador, ordenReferencia, OrderStatus.PAID,
                producto.getPrice().multiply(BigDecimal.valueOf(2)),
                new BigDecimal("5000.00"),
                producto.getPrice().multiply(BigDecimal.valueOf(2)).add(new BigDecimal("5000.00")),
                "Calle 1 # 2-3");
        ordenPagada.addItem(new OrderItem(ordenPagada, producto,
                producto.getName(), producto.getPrice(), 2));
        ordenPagada = orderRepository.save(ordenPagada);

        return new Fixture(comprador.getEmail(), producto.getId(), ordenPagada.getId(), stockInicial);
    }

    private int stockDe(UUID productoId) {
        return productRepository.findById(productoId).orElseThrow().getStock();
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Hilo interrumpido esperando la senal de inicio", e);
        }
    }

    private record Fixture(String compradorEmail, UUID productoId, UUID ordenPagadaId, int stockInicial) {
    }
}