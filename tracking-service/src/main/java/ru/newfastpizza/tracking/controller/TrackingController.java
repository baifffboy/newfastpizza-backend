package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.common.security.HeaderNames;
import ru.newfastpizza.tracking.dto.TrackingResponse;
import ru.newfastpizza.tracking.service.TrackingQueryService;

import java.util.UUID;

/** Отслеживание доставки клиентом (роль CUSTOMER). */
@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
@Tag(name = "Tracking", description = "Позиция курьера и маршрут для клиента")
@SecurityRequirement(name = "bearerAuth")
public class TrackingController {

    private final TrackingQueryService trackingQueryService;

    @Operation(summary = "Где мой заказ: позиция курьера, маршрут, ориентировочное время (опрашивать раз в 5–10 сек)")
    @GetMapping("/orders/{orderId}")
    public TrackingResponse track(@RequestHeader(HeaderNames.USER_ID) UUID customerId, @PathVariable UUID orderId) {
        return trackingQueryService.getForCustomer(customerId, orderId);
    }
}
