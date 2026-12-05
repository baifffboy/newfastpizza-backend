package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.dto.CreateOrderRequest;
import ru.newfastpizza.cart.dto.EstimateRequest;
import ru.newfastpizza.cart.dto.EstimateResponse;
import ru.newfastpizza.cart.dto.OrderResponse;
import ru.newfastpizza.cart.service.OrderService;
import ru.newfastpizza.common.security.HeaderNames;
import ru.newfastpizza.common.web.PageResponse;

import java.util.UUID;

/** Заказы текущего клиента (CUSTOMER). */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Оформление, отмена и история заказов")
@SecurityRequirement(name = "bearerAuth")
public class OrderController {

    private static final int MAX_PAGE_SIZE = 50;

    private final OrderService orderService;

    @Operation(summary = "Предварительный расчёт: сумма корзины и время доставки")
    @PostMapping("/estimate")
    public EstimateResponse estimate(@RequestHeader(HeaderNames.USER_ID) UUID userId,
                                     @Valid @RequestBody EstimateRequest request) {
        return orderService.estimate(userId, request);
    }

    @Operation(summary = "Оформить заказ из корзины")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@RequestHeader(HeaderNames.USER_ID) UUID userId,
                                @Valid @RequestBody CreateOrderRequest request) {
        return orderService.create(userId, request);
    }

    @Operation(summary = "Текущий активный заказ")
    @GetMapping("/active")
    public OrderResponse active(@RequestHeader(HeaderNames.USER_ID) UUID userId) {
        return orderService.getActive(userId);
    }

    @Operation(summary = "История заказов (новые сверху)")
    @GetMapping
    public PageResponse<OrderResponse> history(@RequestHeader(HeaderNames.USER_ID) UUID userId,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return orderService.history(userId, PageRequest.of(Math.max(page, 0), safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Operation(summary = "Заказ по идентификатору")
    @GetMapping("/{id}")
    public OrderResponse get(@RequestHeader(HeaderNames.USER_ID) UUID userId, @PathVariable UUID id) {
        return orderService.get(userId, id);
    }

    @Operation(summary = "Отменить заказ (пока его не принял водитель)")
    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@RequestHeader(HeaderNames.USER_ID) UUID userId, @PathVariable UUID id) {
        return orderService.cancel(userId, id);
    }
}
