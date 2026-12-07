package ru.newfastpizza.cart.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.newfastpizza.cart.dto.AdminOrderResponse;
import ru.newfastpizza.cart.dto.DeliveryAddress;
import ru.newfastpizza.cart.dto.OrderHistoryEntryResponse;
import ru.newfastpizza.cart.dto.OrderItemResponse;
import ru.newfastpizza.cart.dto.OrderResponse;
import ru.newfastpizza.cart.model.Order;
import ru.newfastpizza.cart.model.OrderItem;
import ru.newfastpizza.cart.model.OrderStatusHistory;

/** Преобразования заказов. */
@Mapper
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

    default AdminOrderResponse toAdminResponse(Order order) {
        return new AdminOrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getPhone(),
                order.getAddressText(),
                order.getLatitude(),
                order.getLongitude(),
                order.getStatus(),
                order.getStatus().getLabel(),
                order.getTotalAmount(),
                order.getDriverId(),
                order.getEtaMinutes(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getItems().stream().map(this::toItem).toList());
    }

    @Mapping(target = "toLabel", expression = "java(entry.getToStatus().getLabel())")
    OrderHistoryEntryResponse toHistoryEntry(OrderStatusHistory entry);
}
