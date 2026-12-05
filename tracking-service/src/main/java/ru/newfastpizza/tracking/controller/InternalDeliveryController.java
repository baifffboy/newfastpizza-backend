package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.common.contract.DeliveryEstimateRequest;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.tracking.service.DeliveryEstimateService;

/** Внутренний API для cart-service. Через api-gateway недоступен. */
@Hidden
@RestController
@RequestMapping("/internal/delivery")
@RequiredArgsConstructor
public class InternalDeliveryController {

    private final DeliveryEstimateService estimateService;

    @PostMapping("/estimate")
    public DeliveryEstimateResponse estimate(@RequestBody DeliveryEstimateRequest request) {
        return estimateService.estimate(request);
    }
}
