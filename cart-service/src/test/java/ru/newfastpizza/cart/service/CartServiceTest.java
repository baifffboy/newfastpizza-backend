package ru.newfastpizza.cart.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.cart.dto.CartResponse;
import ru.newfastpizza.cart.mapper.CartMapper;
import ru.newfastpizza.cart.mapper.CartMapperImpl;
import ru.newfastpizza.cart.model.Cart;
import ru.newfastpizza.cart.model.CartItem;
import ru.newfastpizza.cart.model.MenuItem;
import ru.newfastpizza.cart.repository.CartRepository;
import ru.newfastpizza.cart.repository.MenuItemRepository;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.common.exception.NotFoundException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final UUID CUSTOMER = UUID.randomUUID();

    @Mock
    private CartRepository cartRepository;
    @Mock
    private MenuItemRepository menuItemRepository;
    @Spy
    private CartMapper cartMapper = new CartMapperImpl();

    @InjectMocks
    private CartService cartService;

    private MenuItem pizza(long id, String name, String price) {
        MenuItem item = new MenuItem();
        item.setId(id);
        item.setName(name);
        item.setPrice(new BigDecimal(price));
        item.setImageKey("pizza-" + id);
        return item;
    }

    private Cart cartWith(MenuItem menuItem, int quantity) {
        Cart cart = new Cart();
        cart.setCustomerId(CUSTOMER);
        CartItem line = new CartItem();
        line.setCart(cart);
        line.setMenuItem(menuItem);
        line.setQuantity(quantity);
        cart.getItems().add(line);
        return cart;
    }

    @Test
    @DisplayName("Первая пицца: создаётся корзина, сумму считает сервер по цене из меню")
    void addItemCreatesCartAndCalculatesTotal() {
        when(menuItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(pizza(1, "Маргарита", "549.00")));
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.empty());
        when(cartRepository.save(any(Cart.class))).then(returnsFirstArg());

        CartResponse response = cartService.addItem(CUSTOMER, 1L, 2);

        assertThat(response.items()).hasSize(1);
        assertThat(response.itemsCount()).isEqualTo(2);
        assertThat(response.total()).isEqualByComparingTo("1098.00");
        assertThat(response.items().get(0).name()).isEqualTo("Маргарита");
    }

    @Test
    @DisplayName("Повторное добавление той же пиццы увеличивает количество, а не дублирует строку")
    void addExistingItemIncrementsQuantity() {
        MenuItem margherita = pizza(1, "Маргарита", "549.00");
        when(menuItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(margherita));
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cartWith(margherita, 2)));
        when(cartRepository.save(any(Cart.class))).then(returnsFirstArg());

        CartResponse response = cartService.addItem(CUSTOMER, 1L, 3);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(5);
        assertThat(response.total()).isEqualByComparingTo("2745.00");
    }

    @Test
    @DisplayName("Больше 20 одинаковых пицц в строке нельзя")
    void quantityLimitIsEnforced() {
        MenuItem margherita = pizza(1, "Маргарита", "549.00");
        when(menuItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(margherita));
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cartWith(margherita, 19)));

        assertThatThrownBy(() -> cartService.addItem(CUSTOMER, 1L, 2)).isInstanceOf(BadRequestException.class);
        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("Неизвестная или скрытая пицца → NotFoundException")
    void unknownMenuItemIsRejected() {
        when(menuItemRepository.findByIdAndActiveTrue(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(CUSTOMER, 99L, 1)).isInstanceOf(NotFoundException.class);
        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("Количество 0 удаляет строку из корзины")
    void settingQuantityToZeroRemovesLine() {
        Cart cart = cartWith(pizza(1, "Маргарита", "549.00"), 2);
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cart));

        CartResponse response = cartService.setQuantity(CUSTOMER, 1L, 0);

        assertThat(response.items()).isEmpty();
        assertThat(response.total()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Изменение количества в несуществующей корзине → NotFoundException")
    void setQuantityWithoutCartFails() {
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.setQuantity(CUSTOMER, 1L, 3)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("Пустая корзина у нового клиента — не ошибка")
    void getWithoutCartReturnsEmpty() {
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.empty());

        CartResponse response = cartService.get(CUSTOMER);

        assertThat(response.items()).isEmpty();
        assertThat(response.itemsCount()).isZero();
    }

    @Test
    @DisplayName("Очистка опустошает корзину")
    void clearRemovesAllLines() {
        Cart cart = cartWith(pizza(1, "Маргарита", "549.00"), 2);
        when(cartRepository.findByCustomerId(CUSTOMER)).thenReturn(Optional.of(cart));

        cartService.clear(CUSTOMER);

        assertThat(cart.getItems()).isEmpty();
    }
}
