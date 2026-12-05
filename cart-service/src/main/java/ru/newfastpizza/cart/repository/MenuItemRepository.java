package ru.newfastpizza.cart.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.cart.model.MenuItem;

import java.util.List;
import java.util.Optional;

/** Доступ к меню. */
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    List<MenuItem> findAllByActiveTrueOrderById();

    Optional<MenuItem> findByIdAndActiveTrue(Long id);
}
