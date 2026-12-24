package com.ingesoft.shop.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.ingesoft.shop.entity.Order;
import com.ingesoft.shop.enums.OrderStatus;

/**
 * Repositorio de ordenes
 */
public interface OrderRepository extends JpaRepository<Order, UUID> {

    @EntityGraph(attributePaths = { "items" })
    Optional<Order> findByOrderNumberAndUserId(String orderNumber, UUID userId);

    Page<Order> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    @EntityGraph(attributePaths = { "items" })
    Optional<Order> findByUserIdAndId(UUID userId, UUID id);

    @EntityGraph(attributePaths = { "items" })
    Optional<Order> findWithItemsById(UUID id);

    Page<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status, Pageable pageable);

    Page<Order> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
