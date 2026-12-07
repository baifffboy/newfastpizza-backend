package ru.newfastpizza.cart.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderStatus;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Доступ к заказам. */
public interface OrderRepository extends JpaRepository<Order, UUID> {

    Page<Order> findByCustomerId(UUID customerId, Pageable pageable);

    Optional<Order> findByIdAndCustomerId(UUID id, UUID customerId);

    Optional<Order> findFirstByCustomerIdAndStatusIn(UUID customerId, Collection<OrderStatus> statuses);

    boolean existsByCustomerIdAndStatusIn(UUID customerId, Collection<OrderStatus> statuses);

    long countByStatus(OrderStatus status);

    Page<Order> findByStatusIn(Collection<OrderStatus> statuses, Pageable pageable);
}
