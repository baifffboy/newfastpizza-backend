package ru.newfastpizza.cart.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.newfastpizza.common.contract.DeliveryEstimateRequest;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;

/** Синхронный клиент tracking-service: геокодирование и расчёт маршрута. */
@FeignClient(name = "tracking-service", url = "${app.clients.tracking-service.url}")
public interface TrackingClient {

    @PostMapping("/internal/delivery/estimate")
    DeliveryEstimateResponse estimate(@RequestBody DeliveryEstimateRequest request);
}
