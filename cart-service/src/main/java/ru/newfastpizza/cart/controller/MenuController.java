package ru.newfastpizza.cart.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.cart.dto.MenuItemResponse;
import ru.newfastpizza.cart.service.MenuService;

import java.util.List;

/** Публичное меню. */
@RestController
@RequestMapping("/api/menu")
@RequiredArgsConstructor
@Tag(name = "Menu", description = "Меню пицц (публичное)")
public class MenuController {

    private final MenuService menuService;

    @Operation(summary = "Список пицц")
    @GetMapping
    public List<MenuItemResponse> list() {
        return menuService.list();
    }

    @Operation(summary = "Пицца по идентификатору")
    @GetMapping("/{id}")
    public MenuItemResponse get(@PathVariable Long id) {
        return menuService.get(id);
    }
}
