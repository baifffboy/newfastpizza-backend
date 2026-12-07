package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.tracking.dto.AssignDriverRequest;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.service.DeliveryService;

import java.util.UUID;

/** Ручное назначение курьера (роль ADMIN проверяется на api-gateway). */
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@Tag(name = "Admin · Assignment", description = "Ручное назначение курьера на заказ (ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminOrderAssignController {

    private final DeliveryService deliveryService;

    @Operation(summary = "Назначить или заменить курьера, пока водитель не принял заказ")
    @PostMapping("/{orderId}/assign")
    public DeliveryResponse assign(@PathVariable UUID orderId, @Valid @RequestBody AssignDriverRequest request) {
        return deliveryService.assignByAdmin(orderId, request.driverId());
    }
}
