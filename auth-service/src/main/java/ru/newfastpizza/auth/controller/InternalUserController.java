package ru.newfastpizza.auth.controller;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.auth.service.UserAdminService;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;

import java.util.UUID;

/**
 * Внутренний API для других сервисов. Через api-gateway НЕ маршрутизируется
 * (шлюз отвечает 403 на любой путь /internal/**).
 */
@Hidden
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class InternalUserController {

    private final UserAdminService userAdminService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InternalUserResponse create(@Valid @RequestBody InternalCreateUserRequest request) {
        return userAdminService.create(request);
    }

    @PostMapping("/{id}/block")
    public InternalUserResponse block(@PathVariable UUID id) {
        return userAdminService.setBlocked(id, true);
    }

    @PostMapping("/{id}/unblock")
    public InternalUserResponse unblock(@PathVariable UUID id) {
        return userAdminService.setBlocked(id, false);
    }
}
