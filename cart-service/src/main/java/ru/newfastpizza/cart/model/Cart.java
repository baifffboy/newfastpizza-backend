package ru.newfastpizza.cart.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Корзина клиента (у клиента не больше одной). */
@Entity
@Table(name = "cart")
@Getter
@Setter
@NoArgsConstructor
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id", nullable = false, unique = true)
    private UUID customerId;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    /**
     * @param menuItemId идентификатор позиции меню
     * @return строка корзины с этой позицией, если есть
     */
    public Optional<CartItem> findLine(Long menuItemId) {
        return items.stream().filter(i -> i.getMenuItem().getId().equals(menuItemId)).findFirst();
    }

    /**
     * Удаляет строку корзины.
     *
     * @param menuItemId идентификатор позиции меню
     */
    public void removeLine(Long menuItemId) {
        items.removeIf(i -> i.getMenuItem().getId().equals(menuItemId));
    }

    /** Обновляет время изменения. */
    public void touch() {
        this.updatedAt = Instant.now();
    }
}
