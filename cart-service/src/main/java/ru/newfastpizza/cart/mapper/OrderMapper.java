package ru.newfastpizza.cart.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.newfastpizza.cart.dto.DeliveryAddress;
import ru.newfastpizza.cart.dto.OrderItemResponse;
import ru.newfastpizza.cart.dto.OrderResponse;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderItem;

/** Преобразования заказов. */
@Mapper(componentModel = "spring")
public interface OrderMapper {

    @Mapping(target = "lineTotal", expression = "java(item.getUnitPrice().multiply(java.math.BigDecimal.valueOf(item.getQuantity())))")
    OrderItemResponse toItem(OrderItem item);

    default OrderResponse toResponse(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getStatus(),
                order.getStatus().getLabel(),
                order.getPhone(),
                new DeliveryAddress(order.getAddressText(), order.getLatitude(), order.getLongitude()),
                order.getItems().stream().map(this::toItem).toList(),
                order.getTotalAmount(),
                order.getDriverId(),
                order.getEtaMinutes(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
