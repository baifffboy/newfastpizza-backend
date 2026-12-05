package ru.newfastpizza.cart.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.newfastpizza.cart.dto.CartLineResponse;
import ru.newfastpizza.cart.dto.CartResponse;
import ru.newfastpizza.cart.model.Cart;
import ru.newfastpizza.cart.model.CartItem;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** Преобразования корзины. */
@Mapper(componentModel = "spring")
public interface CartMapper {

    @Mapping(target = "menuItemId", source = "menuItem.id")
    @Mapping(target = "name", source = "menuItem.name")
    @Mapping(target = "imageKey", source = "menuItem.imageKey")
    @Mapping(target = "unitPrice", source = "menuItem.price")
    @Mapping(target = "lineTotal", expression = "java(item.getMenuItem().getPrice().multiply(java.math.BigDecimal.valueOf(item.getQuantity())))")
    CartLineResponse toLine(CartItem item);

    default CartResponse toResponse(Cart cart) {
        List<CartLineResponse> lines = cart.getItems().stream()
                .map(this::toLine)
                .sorted(Comparator.comparing(CartLineResponse::menuItemId))
                .toList();
        BigDecimal total = lines.stream().map(CartLineResponse::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        int count = lines.stream().mapToInt(CartLineResponse::quantity).sum();
        return new CartResponse(lines, count, total);
    }

    default CartResponse empty() {
        return new CartResponse(List.of(), 0, BigDecimal.ZERO);
    }
}
