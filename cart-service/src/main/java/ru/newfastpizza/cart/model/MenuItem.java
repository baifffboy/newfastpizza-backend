package ru.newfastpizza.cart.model;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Позиция меню (пицца). */
@Entity
@Table(name = "menu_item")
@Getter
@Setter
@NoArgsConstructor
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    /** Ключ картинки на фронтенде (например, {@code pizza-margherita}). */
    @Column(name = "image_key", nullable = false, length = 100)
    private String imageKey;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "menu_item_ingredient", joinColumns = @JoinColumn(name = "menu_item_id"))
    @OrderColumn(name = "sort_order")
    @Column(name = "name", nullable = false, length = 100)
    private List<String> ingredients = new ArrayList<>();

    /** Неактивные позиции скрыты из меню, но сохраняются в истории заказов. */
    @Column(nullable = false)
    private boolean active = true;
}
