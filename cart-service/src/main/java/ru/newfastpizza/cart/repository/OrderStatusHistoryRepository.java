package ru.newfastpizza.cart.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.cart.model.OrderStatusHistory;

import java.util.List;
import java.util.UUID;

/** Доступ к истории статусов заказов. */
public interface OrderStatusHistoryRepository extends JpaRepository<OrderStatusHistory, UUID> {

    List<OrderStatusHistory> findByOrderIdOrderByCreatedAtAsc(UUID orderId);
}
