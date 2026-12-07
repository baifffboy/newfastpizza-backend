package ru.newfastpizza.cart.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Запись истории изменений статуса заказа: кто, когда и из какого статуса в какой перевёл заказ. */
@Entity
@Table(name = "order_status_history")
@Getter
@Setter
@NoArgsConstructor
public class OrderStatusHistory {

    /** Кто изменил: клиент. */
    public static final String ACTOR_CUSTOMER = "CUSTOMER";
    /** Кто изменил: водитель. */
    public static final String ACTOR_DRIVER = "DRIVER";
    /** Кто изменил: администратор. */
    public static final String ACTOR_ADMIN = "ADMIN";
    /** Кто изменил: система (автоматическое назначение, снятие водителя). */
    public static final String ACTOR_SYSTEM = "SYSTEM";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private OrderStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 20)
    private OrderStatus toStatus;

    @Column(nullable = false, length = 20)
    private String actor;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(length = 500)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Создаёт запись истории. */
    public static OrderStatusHistory of(UUID orderId, OrderStatus from, OrderStatus to, String actor, UUID actorId, String comment) {
        OrderStatusHistory entry = new OrderStatusHistory();
        entry.setOrderId(orderId);
        entry.setFromStatus(from);
        entry.setToStatus(to);
        entry.setActor(actor);
        entry.setActorId(actorId);
        entry.setComment(comment);
        return entry;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
