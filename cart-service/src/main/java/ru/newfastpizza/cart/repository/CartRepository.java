package ru.newfastpizza.cart.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.cart.model.Cart;

import java.util.Optional;
import java.util.UUID;

/** Доступ к корзинам. */
public interface CartRepository extends JpaRepository<Cart, UUID> {

    Optional<Cart> findByCustomerId(UUID customerId);
}
