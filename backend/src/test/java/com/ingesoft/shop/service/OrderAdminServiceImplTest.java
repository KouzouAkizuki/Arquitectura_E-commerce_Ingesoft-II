package com.ingesoft.shop.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.ingesoft.shop.dto.request.UpdateOrderStatusRequest;
import com.ingesoft.shop.dto.response.OrderDetailResponse;
import com.ingesoft.shop.dto.response.OrderResponse;
import com.ingesoft.shop.entity.Order;
import com.ingesoft.shop.entity.OrderItem;
import com.ingesoft.shop.entity.Payment;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.enums.OrderStatus;
import com.ingesoft.shop.enums.PaymentStatus;
import com.ingesoft.shop.enums.Role;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.OrderRepository;
import com.ingesoft.shop.repository.PaymentRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.impl.OrderAdminServiceImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class OrderAdminServiceImplTest {

    private static final BigDecimal PRECIO = new BigDecimal("100000.00");
    private static final BigDecimal ENVIO = new BigDecimal("5000.00");

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProductRepository productRepository;

    private OrderAdminServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new OrderAdminServiceImpl(orderRepository, paymentRepository, productRepository);
    }

    @ParameterizedTest(name = "{0} -> {1} es valida")
    @CsvSource({
            "PENDING,CANCELLED",
            "PAID,SHIPPED",
            "SHIPPED,DELIVERED"
    })
    @DisplayName("F7-3: las transiciones validas que no tocan stock se aplican")
    void transicionesValidas_seAplican(OrderStatus origen, OrderStatus destino) {
        Order orden = ordenConItem(origen);
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));
        when(paymentRepository.findByOrderId(orden.getId())).thenReturn(Optional.empty());

        OrderDetailResponse response = service.updateStatus(orden.getId(),
                new UpdateOrderStatusRequest(destino));

        assertThat(response.status()).isEqualTo(destino);
        verify(productRepository, never()).findByIdForUpdate(any());
    }

    @ParameterizedTest(name = "origen={0}, destino={1} se rechaza")
    @CsvSource({
            "PENDING,PAID",
            "PENDING,SHIPPED",
            "PENDING,DELIVERED",
            "PAID,PENDING",
            "PAID,DELIVERED",
            "SHIPPED,PENDING",
            "SHIPPED,PAID",
            "SHIPPED,CANCELLED",
            "DELIVERED,PENDING",
            "DELIVERED,SHIPPED",
            "DELIVERED,CANCELLED",
            "CANCELLED,PENDING",
            "CANCELLED,PAID"
    })
    @DisplayName("F7-3: toda transicion invalida lanza ORDER_STATUS_INVALID sin mutar la orden")
    void transicionesInvalidas_lanzaOrderStatusInvalid(OrderStatus origen, OrderStatus destino) {
        Order orden = ordenConItem(origen);
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));

        BusinessException ex = catchThrowableOfType(
                () -> service.updateStatus(orden.getId(), new UpdateOrderStatusRequest(destino)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATUS_INVALID);
        assertThat(ex.getMessage()).contains(origen.name()).contains(destino.name());
        assertThat(orden.getStatus()).isEqualTo(origen);
        verify(productRepository, never()).findByIdForUpdate(any());
    }

    @ParameterizedTest(name = "estado terminal {0} no admite transiciones")
    @EnumSource(value = OrderStatus.class, names = { "DELIVERED", "CANCELLED" })
    @DisplayName("F7-3: los estados terminales no admiten ninguna transicion")
    void estadosTerminales_rechazanTodasLasTransiciones(OrderStatus terminal) {
        for (OrderStatus destino : OrderStatus.values()) {
            Order orden = ordenConItem(terminal);
            when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));

            BusinessException ex = catchThrowableOfType(
                    () -> service.updateStatus(orden.getId(), new UpdateOrderStatusRequest(destino)),
                    BusinessException.class);

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_STATUS_INVALID);
        }
    }

    @Test
    @DisplayName("F1-1: PAID -> CANCELLED restaura el stock con bloqueo pesimista")
    void cancelarOrdenPagada_restauraStockConBloqueo() {
        Order orden = ordenConItem(OrderStatus.PAID);
        Product productoBloqueado = producto("Teclado", 4);
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));
        when(productRepository.findByIdForUpdate(productoBloqueado.getId()))
                .thenReturn(productoBloqueado);
        when(paymentRepository.findByOrderId(orden.getId())).thenReturn(Optional.empty());

        service.updateStatus(orden.getId(), new UpdateOrderStatusRequest(OrderStatus.CANCELLED));

        verify(productRepository).findByIdForUpdate(productoBloqueado.getId());
        assertThat(productoBloqueado.getStock()).isEqualTo(6);
    }

    @Test
    @DisplayName("F1-1: PENDING -> CANCELLED no restaura stock (nunca se desconto)")
    void cancelarOrdenPendiente_noRestauraStock() {
        Order orden = ordenConItem(OrderStatus.PENDING);
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));
        when(paymentRepository.findByOrderId(orden.getId())).thenReturn(Optional.empty());

        service.updateStatus(orden.getId(), new UpdateOrderStatusRequest(OrderStatus.CANCELLED));

        verify(productRepository, never()).findByIdForUpdate(any());
    }

    @Test
    @DisplayName("F1-1: si el producto ya no existe, la cancelacion falla con PRODUCT_NOT_FOUND")
    void cancelarOrdenProductoInexistente_lanzaProductNotFound() {
        Order orden = ordenConItem(OrderStatus.PAID);
        UUID productoId = orden.getItems().get(0).getProduct().getId();
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));
        when(productRepository.findByIdForUpdate(productoId)).thenReturn(null);

        BusinessException ex = catchThrowableOfType(
                () -> service.updateStatus(orden.getId(), new UpdateOrderStatusRequest(OrderStatus.CANCELLED)),
                BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.PRODUCT_NOT_FOUND);
    }

    @Test
    @DisplayName("F7-3: orden inexistente lanza ORDER_NOT_FOUND")
    void ordenInexistente_lanzaOrderNotFound() {
        UUID id = UUID.randomUUID();
        when(orderRepository.findWithItemsById(id)).thenReturn(Optional.empty());

        BusinessException ex = catchThrowableOfType(
                () -> service.detail(id), BusinessException.class);

        assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ORDER_NOT_FOUND);
    }

    @Test
    @DisplayName("F7-1: list con status filtra por estado")
    void list_conStatus_filtraPorEstado() {
        Order orden = ordenConItem(OrderStatus.PAID);
        Page<Order> pagina = new PageImpl<>(List.of(orden));
        when(orderRepository.findByStatusOrderByCreatedAtDesc(eq(OrderStatus.PAID), any(Pageable.class)))
                .thenReturn(pagina);

        Page<OrderResponse> resultado = service.list(OrderStatus.PAID, 0, 10);

        assertThat(resultado.getContent()).hasSize(1);
        assertThat(resultado.getContent().get(0).status()).isEqualTo(OrderStatus.PAID);
        verify(orderRepository, never()).findAllByOrderByCreatedAtDesc(any(Pageable.class));
    }

    @Test
    @DisplayName("F7-1: list sin status devuelve todas las ordenes")
    void list_sinStatus_devuelveTodas() {
        Order orden = ordenConItem(OrderStatus.PENDING);
        Page<Order> pagina = new PageImpl<>(List.of(orden));
        when(orderRepository.findAllByOrderByCreatedAtDesc(any(Pageable.class))).thenReturn(pagina);

        Page<OrderResponse> resultado = service.list(null, 0, 10);

        assertThat(resultado.getContent()).hasSize(1);
        verify(orderRepository, never()).findByStatusOrderByCreatedAtDesc(any(), any(Pageable.class));
    }

    @Test
    @DisplayName("F7-1: detail incluye el pago cuando existe")
    void detail_conPago_incluyePayment() {
        Order orden = ordenConItem(OrderStatus.PAID);
        ReflectionTestUtils.setField(orden, "id", UUID.randomUUID());
        Payment pago = new Payment(orden.getId(), PaymentStatus.CONFIRMED, "SIMULADA", "TARJETA",
                PRECIO, "4242424242424242", null);
        when(orderRepository.findWithItemsById(orden.getId())).thenReturn(Optional.of(orden));
        when(paymentRepository.findByOrderId(orden.getId())).thenReturn(Optional.of(pago));

        OrderDetailResponse response = service.detail(orden.getId());

        assertThat(response.payment()).isNotNull();
        assertThat(response.payment().status()).isEqualTo(PaymentStatus.CONFIRMED);
    }

    private Order ordenConItem(OrderStatus estado) {
        User usuario = new User("Ana", "ana@demo.com", "hash-simulado", Role.USER);
        Product producto = producto("Teclado", 4);
        Order orden = new Order(usuario, "ORD-TEST0001", estado, PRECIO, ENVIO,
                PRECIO.add(ENVIO), "Calle 1 # 2-3");
        orden.addItem(new OrderItem(orden, producto, producto.getName(), PRECIO, 2));
        return orden;
    }

    private Product producto(String nombre, int stock) {
        return new Product(nombre, "Descripcion de " + nombre, PRECIO, stock, null);
    }
}