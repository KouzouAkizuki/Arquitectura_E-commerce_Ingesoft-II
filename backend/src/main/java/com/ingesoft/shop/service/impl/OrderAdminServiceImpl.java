package com.ingesoft.shop.service.impl;

import java.util.Comparator;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ingesoft.shop.dto.request.UpdateOrderStatusRequest;
import com.ingesoft.shop.dto.response.OrderDetailResponse;
import com.ingesoft.shop.dto.response.OrderResponse;
import com.ingesoft.shop.entity.Order;
import com.ingesoft.shop.entity.OrderItem;
import com.ingesoft.shop.entity.Payment;
import com.ingesoft.shop.entity.Product;
import com.ingesoft.shop.enums.OrderStatus;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.OrderRepository;
import com.ingesoft.shop.repository.PaymentRepository;
import com.ingesoft.shop.repository.ProductRepository;
import com.ingesoft.shop.service.IOrderAdminService;

/**
 * Servicio de administración de órdenes: aplica la máquina de estados de la orden y
 * repone el stock cuando una orden pagada se cancela.
 */
@Service
public class OrderAdminServiceImpl implements IOrderAdminService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;

    public OrderAdminServiceImpl(OrderRepository orderRepository, PaymentRepository paymentRepository,
            ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> list(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<Order> orders = status == null
                ? orderRepository.findAllByOrderByCreatedAtDesc(pageable)
                : orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return orders.map(OrderResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailResponse detail(UUID id) {
        Order order = findOrderWithItems(id);
        Payment payment = paymentRepository.findByOrderId(id).orElse(null);
        return OrderDetailResponse.from(order, payment);
    }

    @Override
    @Transactional
    public OrderDetailResponse updateStatus(UUID id, UpdateOrderStatusRequest request) {
        Order order = findOrderWithItems(id);
        OrderStatus current = order.getStatus();
        OrderStatus newStatus = request.status();
        validateTransition(current, newStatus);
        order.changeStatus(newStatus);
        if (newStatus == OrderStatus.CANCELLED && current == OrderStatus.PAID) {
            restoreStock(order);
        }
        Payment payment = paymentRepository.findByOrderId(id).orElse(null);
        return OrderDetailResponse.from(order, payment);
    }

    private void validateTransition(OrderStatus from, OrderStatus to) {
        boolean valid = switch (from) {
            case PENDING -> to == OrderStatus.CANCELLED;
            case PAID -> to == OrderStatus.SHIPPED || to == OrderStatus.CANCELLED;
            case SHIPPED -> to == OrderStatus.DELIVERED;
            default -> false;
        };
        if (!valid) {
            throw new BusinessException(ErrorCode.ORDER_STATUS_INVALID,
                    String.format("Transición de estado no permitida: %s → %s", from, to));
        }
    }

    private void restoreStock(Order order) {
        order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .forEach(item -> restoreItemStock(item));
    }

    private void restoreItemStock(OrderItem item) {
        Product product = productRepository.findByIdForUpdate(item.getProduct().getId());
        if (product == null) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND,
                    "El producto " + item.getProduct().getId() + " ya no existe");
        }
        product.setStock(product.getStock() + item.getQuantity());
    }

    private Order findOrderWithItems(UUID id) {
        return orderRepository.findWithItemsById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND,
                        "La orden " + id + " no existe"));
    }
}
