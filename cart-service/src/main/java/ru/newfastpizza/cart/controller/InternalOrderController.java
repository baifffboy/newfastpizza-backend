package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.service.OrderService;
import ru.newfastpizza.common.contract.DeliveryStageRequest;

import java.util.UUID;

/** Внутренний API для tracking-service. Через api-gateway недоступен. */
@Hidden
@RestController
@RequestMapping("/internal/orders")
@RequiredArgsConstructor
public class InternalOrderController {

    private final OrderService orderService;

    @PutMapping("/{orderId}/stage")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void applyStage(@PathVariable UUID orderId, @Valid @RequestBody DeliveryStageRequest request) {
        orderService.applyDeliveryStage(orderId, request);
    }
}
