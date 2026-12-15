package ru.newfastpizza.tracking.controller;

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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.common.security.HeaderNames;
import ru.newfastpizza.common.web.PageResponse;
import ru.newfastpizza.tracking.dto.AdminDeliveryResponse;
import ru.newfastpizza.tracking.dto.ApplicationChecksRequest;
import ru.newfastpizza.tracking.dto.AdminDriverResponse;
import ru.newfastpizza.tracking.dto.DriverApplicationResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.dto.RejectApplicationRequest;
import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.service.DriverAdminService;
import ru.newfastpizza.tracking.service.DriverApplicationService;

import java.util.UUID;

/** Администрирование водителей (роль ADMIN проверяется на api-gateway). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin · Drivers", description = "Заявки водителей и управление водителями (ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminDriverController {

    private static final int MAX_PAGE_SIZE = 100;

    private final DriverApplicationService applicationService;
    private final DriverAdminService driverAdminService;

    @Operation(summary = "Заявки водителей (по умолчанию ожидающие)")
    @GetMapping("/driver-applications")
    public PageResponse<DriverApplicationResponse> applications(@RequestParam(required = false) ApplicationStatus status,
                                                                @RequestParam(defaultValue = "0") int page,
                                                                @RequestParam(defaultValue = "20") int size) {
        return applicationService.list(status, pageable(page, size, "createdAt"));
    }

    @Operation(summary = "Одобрить заявку: создаётся учётная запись водителя")
    @PostMapping("/driver-applications/{id}/approve")
    public DriverResponse approve(@RequestHeader(HeaderNames.USER_ID) UUID adminId, @PathVariable UUID id) {
        return applicationService.approve(adminId, id);
    }

    @Operation(summary = "Отклонить заявку")
    @PostMapping("/driver-applications/{id}/reject")
    public DriverApplicationResponse reject(@RequestHeader(HeaderNames.USER_ID) UUID adminId, @PathVariable UUID id,
                                            @Valid @RequestBody(required = false) RejectApplicationRequest request) {
        return applicationService.reject(adminId, id, request == null ? null : request.reason());
    }

    @Operation(summary = "Отметить проверки кандидата: документы, медосмотр, проверка навыков")
    @PatchMapping("/driver-applications/{id}/checks")
    public DriverApplicationResponse updateChecks(@PathVariable UUID id, @RequestBody ApplicationChecksRequest request) {
        return applicationService.updateChecks(id, request);
    }

    @Operation(summary = "Список водителей: телефон, число доставленных заказов и признак «онлайн»")
    @GetMapping("/drivers")
    public PageResponse<AdminDriverResponse> drivers(@RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return driverAdminService.list(pageable(page, size, "createdAt"));
    }

    @Operation(summary = "История доставок водителя (назначенные на него заказы, новые сверху)")
    @GetMapping("/drivers/{id}/deliveries")
    public PageResponse<AdminDeliveryResponse> deliveries(@PathVariable UUID id,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return driverAdminService.deliveries(id, pageable(page, size, "createdAt"));
    }

    @Operation(summary = "Заблокировать водителя")
    @PostMapping("/drivers/{id}/block")
    public DriverResponse block(@PathVariable UUID id) {
        return driverAdminService.block(id);
    }

    @Operation(summary = "Разблокировать водителя")
    @PostMapping("/drivers/{id}/unblock")
    public DriverResponse unblock(@PathVariable UUID id) {
        return driverAdminService.unblock(id);
    }

    private PageRequest pageable(int page, int size, String sortBy) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, sortBy));
    }
}
