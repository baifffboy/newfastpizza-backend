package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.dto.MenuItemRequest;
import ru.newfastpizza.cart.dto.MenuItemResponse;
import ru.newfastpizza.cart.service.MenuService;

/** Управление меню (роль ADMIN проверяется на api-gateway). */
@RestController
@RequestMapping("/api/admin/menu")
@RequiredArgsConstructor
@Tag(name = "Admin · Menu", description = "Управление меню (ADMIN)")
@SecurityRequirement(name = "bearerAuth")
public class AdminMenuController {

    private final MenuService menuService;

    @Operation(summary = "Добавить пиццу")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MenuItemResponse create(@Valid @RequestBody MenuItemRequest request) {
        return menuService.create(request);
    }

    @Operation(summary = "Изменить пиццу")
    @PutMapping("/{id}")
    public MenuItemResponse update(@PathVariable Long id, @Valid @RequestBody MenuItemRequest request) {
        return menuService.update(id, request);
    }

    @Operation(summary = "Скрыть пиццу из меню")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) {
        menuService.deactivate(id);
    }
}
