package ru.newfastpizza.tracking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.contract.OrderStatsResponse;

import java.util.UUID;

/** Клиент cart-service: синхронная смена статуса заказа (cart-service — владелец статуса). */
@FeignClient(name = "cart-service", url = "${app.clients.cart-service.url}")
public interface OrderClient {

    @GetMapping("/internal/orders/stats")
    OrderStatsResponse stats();

    @PutMapping("/internal/orders/{orderId}/stage")
    void updateStage(@PathVariable("orderId") UUID orderId, @RequestBody DeliveryStageRequest request);
}
