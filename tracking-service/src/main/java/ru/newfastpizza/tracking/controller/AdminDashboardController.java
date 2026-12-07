package ru.newfastpizza.tracking.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.tracking.dto.DashboardResponse;
import ru.newfastpizza.tracking.service.AdminDashboardService;

/** Сводка для обзорной страницы администратора. */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@Tag(name = "Admin · Dashboard", description = "Статистика: заказы, водители, заявки (ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    @Operation(summary = "Заказы (всего, в работе, завершённые, отменённые), водители (всего, заблокированные, по статусам), заявки на рассмотрении")
    @GetMapping
    public DashboardResponse dashboard() {
        return dashboardService.get();
    }
}
