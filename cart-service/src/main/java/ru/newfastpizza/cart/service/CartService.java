package ru.newfastpizza.cart.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.cart.dto.CartResponse;
import ru.newfastpizza.cart.mapper.CartMapper;
import ru.newfastpizza.cart.model.Cart;
import ru.newfastpizza.cart.model.CartItem;
import ru.newfastpizza.cart.model.MenuItem;
import ru.newfastpizza.cart.repository.CartRepository;
import ru.newfastpizza.cart.repository.MenuItemRepository;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.NotFoundException;

import java.util.UUID;

/** Операции с корзиной клиента. Цены берутся только из меню на сервере. */
@Service
@RequiredArgsConstructor
public class CartService {

    /** Максимум одинаковых пицц в одной строке корзины. */
    static final int MAX_QUANTITY = 20;

    private final CartRepository cartRepository;
    private final MenuItemRepository menuItemRepository;
    private final CartMapper cartMapper;

    /**
     * @param customerId клиент
     * @return корзина (пустая, если ещё не создавалась)
     */
    @Transactional(readOnly = true)
    public CartResponse get(UUID customerId) {
        return cartRepository.findByCustomerId(customerId).map(cartMapper::toResponse).orElseGet(cartMapper::empty);
    }

    /**
     * Добавляет пиццу в корзину; если она уже есть — увеличивает количество.
     *
     * @param customerId клиент
     * @param menuItemId позиция меню
     * @param quantity   сколько добавить
     * @return обновлённая корзина
     */
    @Transactional
    public CartResponse addItem(UUID customerId, Long menuItemId, int quantity) {
        MenuItem menuItem = findMenuItem(menuItemId);
        Cart cart = cartRepository.findByCustomerId(customerId).orElseGet(() -> newCart(customerId));
        CartItem line = cart.findLine(menuItemId).orElse(null);
        if (line == null) {
            line = new CartItem();
            line.setCart(cart);
            line.setMenuItem(menuItem);
            line.setQuantity(quantity);
            cart.getItems().add(line);
        } else {
            checkQuantity(line.getQuantity() + quantity);
            line.setQuantity(line.getQuantity() + quantity);
        }
        checkQuantity(line.getQuantity());
        cart.touch();
        return cartMapper.toResponse(cartRepository.save(cart));
    }

    /**
     * Устанавливает количество в строке; 0 удаляет строку.
     *
     * @param customerId клиент
     * @param menuItemId позиция меню
     * @param quantity   новое количество
     * @return обновлённая корзина
     */
    @Transactional
    public CartResponse setQuantity(UUID customerId, Long menuItemId, int quantity) {
        Cart cart = cartRepository.findByCustomerId(customerId)
                .orElseThrow(() -> new NotFoundException("Корзина пуста"));
        CartItem line = cart.findLine(menuItemId)
                .orElseThrow(() -> new NotFoundException("Позиции нет в корзине"));
        if (quantity == 0) {
            cart.removeLine(menuItemId);
        } else {
            checkQuantity(quantity);
            line.setQuantity(quantity);
        }
        cart.touch();
        return cartMapper.toResponse(cart);
    }

    /**
     * @param customerId клиент
     * @param menuItemId позиция меню
     * @return обновлённая корзина
     */
    @Transactional
    public CartResponse removeItem(UUID customerId, Long menuItemId) {
        Cart cart = cartRepository.findByCustomerId(customerId).orElse(null);
        if (cart == null) {
            return cartMapper.empty();
        }
        cart.removeLine(menuItemId);
        cart.touch();
        return cartMapper.toResponse(cart);
    }

    /**
     * Очищает корзину.
     *
     * @param customerId клиент
     */
    @Transactional
    public void clear(UUID customerId) {
        cartRepository.findByCustomerId(customerId).ifPresent(cart -> {
            cart.getItems().clear();
            cart.touch();
        });
    }

    private MenuItem findMenuItem(Long id) {
        return menuItemRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new NotFoundException("Позиция меню " + id + " не найдена"));
    }

    private Cart newCart(UUID customerId) {
        Cart cart = new Cart();
        cart.setCustomerId(customerId);
        return cart;
    }

    private void checkQuantity(int quantity) {
        if (quantity > MAX_QUANTITY) {
            throw new BadRequestException("Нельзя заказать больше " + MAX_QUANTITY + " одинаковых пицц");
        }
    }
}
