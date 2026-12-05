package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.common.security.HeaderNames;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.dto.DriverStatusRequest;
import ru.newfastpizza.tracking.dto.LocationPingRequest;
import ru.newfastpizza.tracking.service.DeliveryService;
import ru.newfastpizza.tracking.service.DriverService;

import java.util.UUID;

/** API мобильного приложения водителя (роль DRIVER проверяется на api-gateway). */
@RestController
@RequestMapping("/api/driver")
@RequiredArgsConstructor
@Tag(name = "Driver", description = "Позиция, статус и доставки водителя")
@SecurityRequirement(name = "bearerAuth")
public class DriverController {

    private final DriverService driverService;
    private final DeliveryService deliveryService;

    @Operation(summary = "Профиль и статус водителя")
    @GetMapping("/me")
    public DriverResponse me(@RequestHeader(HeaderNames.USER_ID) UUID driverId) {
        return driverService.me(driverId);
    }

    @Operation(summary = "Отправить позицию (раз в ~10 сек) и, при необходимости, статус")
    @PostMapping("/location")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void location(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @Valid @RequestBody LocationPingRequest request) {
        driverService.ping(driverId, request);
    }

    @Operation(summary = "Сменить статус: свободен / в пути / в филиале")
    @PutMapping("/status")
    public DriverResponse status(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @Valid @RequestBody DriverStatusRequest request) {
        return driverService.changeStatus(driverId, request.status());
    }

    @Operation(summary = "Текущая доставка (204, если нет). Используется для опроса новых назначений")
    @GetMapping("/deliveries/current")
    public ResponseEntity<DeliveryResponse> current(@RequestHeader(HeaderNames.USER_ID) UUID driverId) {
        return driverService.currentDelivery(driverId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Принять назначенный заказ")
    @PostMapping("/deliveries/{id}/accept")
    public DeliveryResponse accept(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @PathVariable UUID id) {
        return deliveryService.accept(driverId, id);
    }

    @Operation(summary = "Отказаться от назначенного заказа")
    @PostMapping("/deliveries/{id}/decline")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decline(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @PathVariable UUID id) {
        deliveryService.decline(driverId, id);
    }

    @Operation(summary = "Забрал заказ, выезжаю к клиенту (статус «в пути»)")
    @PostMapping("/deliveries/{id}/pickup")
    public DeliveryResponse pickup(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @PathVariable UUID id) {
        return deliveryService.pickup(driverId, id);
    }

    @Operation(summary = "Заказ вручён клиенту")
    @PostMapping("/deliveries/{id}/complete")
    public DeliveryResponse complete(@RequestHeader(HeaderNames.USER_ID) UUID driverId, @PathVariable UUID id) {
        return deliveryService.complete(driverId, id);
    }
}
