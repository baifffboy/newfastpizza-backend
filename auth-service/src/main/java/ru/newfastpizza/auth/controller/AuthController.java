package ru.newfastpizza.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.auth.dto.LoginRequest;
import ru.newfastpizza.auth.dto.RefreshRequest;
import ru.newfastpizza.auth.dto.RegisterRequest;
import ru.newfastpizza.auth.dto.TokenResponse;
import ru.newfastpizza.auth.dto.UserResponse;
import ru.newfastpizza.auth.service.AuthService;
import ru.newfastpizza.common.security.HeaderNames;

import java.util.UUID;

/** Публичный API регистрации и входа. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Регистрация клиентов, вход всех ролей, обновление токенов")
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Регистрация клиента")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Вход (клиент, водитель, администратор)")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Обновление пары токенов")
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @Operation(summary = "Профиль текущего пользователя", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public UserResponse me(@RequestHeader(HeaderNames.USER_ID) UUID userId) {
        return authService.getProfile(userId);
    }
}
