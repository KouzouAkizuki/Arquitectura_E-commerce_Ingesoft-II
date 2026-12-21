package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.ingesoft.shop.dto.request.AddCartItemRequest;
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
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.CartItemRepository;
import com.ingesoft.shop.repository.CartRepository;
import com.ingesoft.shop.repository.OrderRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.repository.UserRepository;
import com.ingesoft.shop.service.impl.CartServiceImpl;
import com.ingesoft.shop.service.impl.CheckoutServiceImpl;
import com.ingesoft.shop.service.impl.OrderAdminServiceImpl;

@SpringBootTest
@ActiveProfiles("h2")
class StockConcurrencyIntegrationTest {

    private static final int REPS = 20;
    private static final String CARD_APPROVED = "4242424242424242";

    @Autowired
    private CheckoutServiceImpl checkoutService;

    @Autowired
    private OrderAdminServiceImpl orderAdminService;

    @Autowired
    private CartServiceImpl cartService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    @Autowired
    private OrderRepository orderRepository;

    @RepeatedTest(REPS)
    @DisplayName("F5-3 E1: dos checkouts concurrentes sobre stock=4 dejan exactamente un exito y stock=2")
    void dosCheckoutsConcurrentes_sobreStockCuatro_soloUnoGana() throws Exception {
        Fixture fixture = prepararFixture(4);

        AtomicInteger exitos = new AtomicInteger();
        AtomicInteger rechazosPorStock = new AtomicInteger();
        AtomicInteger otrosErrores = new AtomicInteger();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = List.of(
                    executor.submit(checkoutTarea(fixture.compradorEmail(), exitos,
                            rechazosPorStock, otrosErrores, startLatch)),
                    executor.submit(checkoutTarea(fixture.compradorEmail(), exitos,
                            rechazosPorStock, otrosErrores, startLatch)));

            startLatch.countDown();
            for (Future<Void> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        int stockFinal = stockDe(fixture.productoId());
        assertThat(stockFinal)
                .as("el stock nunca queda negativo")
                .isGreaterThanOrEqualTo(0);
        assertThat(exitos.get())
                .as("exactamente un checkout confirmo el pago")
                .isEqualTo(1);
        assertThat(otrosErrores.get())
                .as("el otro checkout fue rechazado (carrito vacio u otra regla de negocio)")
                .isEqualTo(1);
        assertThat(stockFinal)
                .as("4 - 2 (un unico descuento) = 2 unidades restantes")
                .isEqualTo(2);
    }

    @RepeatedTest(REPS)
    @DisplayName("F5-3 E2: checkout concurrente con cancelacion deja el stock final igual al inicial")
    void checkoutConcurrente_conCancelacion_stockFinalIgualAlInicial() throws Exception {
        Fixture fixture = prepararFixture(4);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        try {
            Future<Void> checkoutFuture = executor.submit(() -> {
                await(startLatch);
                checkoutService.checkout(fixture.compradorEmail(),
                        new CheckoutRequest("Calle 1 # 2-3", pago()));
                return null;
            });
            Future<Void> cancelFuture = executor.submit(() -> {
                await(startLatch);
                orderAdminService.updateStatus(fixture.ordenPagadaId(),
                        new UpdateOrderStatusRequest(OrderStatus.CANCELLED));
                return null;
            });

            startLatch.countDown();
            checkoutFuture.get(10, TimeUnit.SECONDS);
            cancelFuture.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        int stockFinal = stockDe(fixture.productoId());
        assertThat(stockFinal)
                .as("la cancelación restituye lo descontado; el stock final vuelve al inicial")
                .isEqualTo(fixture.stockInicial());
        assertThat(stockFinal).isNotNegative();
    }

    @RepeatedTest(REPS)
    @DisplayName("F5-3 E3: add-to-cart concurrente no decrementa el stock (solo el checkout lo hace)")
    void addToCartConcurrente_noDecrementaStock() throws Exception {
        Fixture fixture = prepararFixture(10);

        AtomicInteger agregados = new AtomicInteger();
        AtomicInteger otrosErrores = new AtomicInteger();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        try {
            List<Future<Void>> futures = List.of(
                    executor.submit(addToCartTarea(fixture.compradorEmail(),
                            fixture.productoId(), agregados, otrosErrores, startLatch)),
                    executor.submit(addToCartTarea(fixture.compradorEmail(),
                            fixture.productoId(), agregados, otrosErrores, startLatch)));

            startLatch.countDown();
            for (Future<Void> future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }
        assertThat(stockDe(fixture.productoId()))
                .as("el add-to-cart valida stock pero no lo descuenta")
                .isEqualTo(fixture.stockInicial());
        assertThat(otrosErrores.get()).isZero();
    }

    private Callable<Void> checkoutTarea(String email, AtomicInteger exitos,
            AtomicInteger rechazosPorStock, AtomicInteger otrosErrores, CountDownLatch startLatch) {
        return () -> {
            await(startLatch);
            try {
                checkoutService.checkout(email,
                        new CheckoutRequest("Calle 1 # 2-3", pago()));
                exitos.incrementAndGet();
            } catch (BusinessException ex) {
                otrosErrores.incrementAndGet();
            } catch (RuntimeException ex) {
                otrosErrores.incrementAndGet();
            }
            return null;
        };
    }

    private Callable<Void> addToCartTarea(String email, UUID productoId, AtomicInteger agregados,
            AtomicInteger otrosErrores, CountDownLatch startLatch) {
        return () -> {
            await(startLatch);
            try {
                cartService.add(email, new AddCartItemRequest(productoId, 1));
                agregados.incrementAndGet();
            } catch (BusinessException ex) {
                otrosErrores.incrementAndGet();
            }
            return null;
        };
    }

    private PaymentData pago() {
        return new PaymentData("tarjeta", CARD_APPROVED, "Comprador Demo");
    }

    private Fixture prepararFixture(int stockInicial) {
        String sufijo = UUID.randomUUID().toString();
        User comprador = userRepository.save(new User("Comprador " + sufijo,
                "concurrency-" + sufijo + "@demo.com", "hash-simulado", Role.USER));
        Product producto = productRepository.save(new Product("Producto Conc " + sufijo,
                "Producto para prueba de concurrencia", new BigDecimal("1000.00"), stockInicial, null));

        Cart carrito = cartRepository.save(new Cart(comprador));
        carrito.addItem(new CartItem(carrito, producto, 2, producto.getPrice()));
        cartRepository.saveAndFlush(carrito);

        Order ordenPagada = new Order(comprador, "ORD-CANCEL-" + sufijo.substring(0, 8).toUpperCase(),
                OrderStatus.PAID,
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

    private record Fixture(String compradorEmail, UUID productoId, UUID ordenPagadaId,
            int stockInicial) {
    }
}