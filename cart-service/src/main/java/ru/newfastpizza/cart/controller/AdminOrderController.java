package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.dto.AdminOrderResponse;
import ru.newfastpizza.cart.dto.AdminStatusChangeRequest;
import ru.newfastpizza.cart.dto.OrderHistoryEntryResponse;
import ru.newfastpizza.cart.model.OrderStatus;
import ru.newfastpizza.cart.service.OrderService;
import ru.newfastpizza.common.contract.OrderStatsResponse;
import ru.newfastpizza.common.security.HeaderNames;
import ru.newfastpizza.common.web.PageResponse;

import java.util.List;
import java.util.UUID;

/**
 * Заказы для администратора (роль ADMIN проверяется на api-gateway). Назначение курьера вручную находится в
 * tracking-service: {@code POST /api/admin/orders/{id}/assign}.
 */
@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@Tag(name = "Admin · Orders", description = "Заказы: просмотр, подробности, история, ручная смена статуса (ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminOrderController {

    private static final int MAX_PAGE_SIZE = 100;

    private final OrderService orderService;

    @Operation(summary = "Все заказы, новые сверху. Фильтр: ?status=PREPARING,ON_THE_WAY (через запятую)")
    @GetMapping
    public PageResponse<AdminOrderResponse> list(@RequestParam(required = false) List<OrderStatus> status,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "50") int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return orderService.adminList(status,
                PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Operation(summary = "Счётчики заказов: всего, в работе, доставлено, отменено")
    @GetMapping("/stats")
    public OrderStatsResponse stats() {
        return orderService.adminStats();
    }

    @Operation(summary = "Подробности заказа (состав, адрес, водитель)")
    @GetMapping("/{id}")
    public AdminOrderResponse get(@PathVariable UUID id) {
        return orderService.adminGet(id);
    }

    @Operation(summary = "История смены статусов заказа: кто, когда, из какого в какой")
    @GetMapping("/{id}/history")
    public List<OrderHistoryEntryResponse> history(@PathVariable UUID id) {
        return orderService.adminHistory(id);
    }

    @Operation(summary = "Ручная смена статуса. Разрешено только CANCELLED (любой активный заказ) и DELIVERED (только из «в пути»)")
    @PatchMapping("/{id}/status")
    public AdminOrderResponse changeStatus(@RequestHeader(HeaderNames.USER_ID) UUID adminId, @PathVariable UUID id,
                                           @Valid @RequestBody AdminStatusChangeRequest request) {
        return orderService.adminChangeStatus(adminId, id, request.status(), request.comment());
    }
}
