package ru.newfastpizza.cart.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.cart.dto.MenuItemResponse;
import ru.newfastpizza.cart.mapper.MenuMapper;
import ru.newfastpizza.cart.mapper.MenuMapperImpl;
import ru.newfastpizza.cart.model.MenuItem;
import ru.newfastpizza.cart.repository.MenuItemRepository;
import ru.newfastpizza.common.exception.NotFoundException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MenuServiceTest {

    @Mock
    private MenuItemRepository menuItemRepository;
    @Spy
    private MenuMapper menuMapper = new MenuMapperImpl();

    @InjectMocks
    private MenuService menuService;

    private MenuItem pizza() {
        MenuItem item = new MenuItem();
        item.setId(1L);
        item.setName("Маргарита");
        item.setDescription("Томатный соус, моцарелла, свежий базилик");
        item.setPrice(new BigDecimal("549.00"));
        item.setImageKey("pizza-margherita");
        item.setIngredients(List.of("Моцарелла", "Базилик", "Томатный соус", "Оливковое масло"));
        return item;
    }

    @Test
    @DisplayName("Меню отдаёт поля, нужные фронтенду, с сохранением порядка ингредиентов")
    void listMapsAllFrontendFields() {
        when(menuItemRepository.findAllByActiveTrueOrderById()).thenReturn(List.of(pizza()));

        List<MenuItemResponse> menu = menuService.list();

        assertThat(menu).hasSize(1);
        MenuItemResponse first = menu.get(0);
        assertThat(first.id()).isEqualTo(1L);
        assertThat(first.name()).isEqualTo("Маргарита");
        assertThat(first.price()).isEqualByComparingTo("549");
        assertThat(first.imageKey()).isEqualTo("pizza-margherita");
        assertThat(first.ingredients()).containsExactly("Моцарелла", "Базилик", "Томатный соус", "Оливковое масло");
    }

    @Test
    @DisplayName("Скрытая пицца недоступна по id")
    void inactiveItemIsNotFound() {
        when(menuItemRepository.findByIdAndActiveTrue(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> menuService.get(5L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("Деактивация скрывает позицию, но не удаляет её")
    void deactivateOnlyHidesItem() {
        MenuItem item = pizza();
        when(menuItemRepository.findByIdAndActiveTrue(1L)).thenReturn(Optional.of(item));

        menuService.deactivate(1L);

        assertThat(item.isActive()).isFalse();
    }
}
