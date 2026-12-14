package ru.newfastpizza.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.newfastpizza.auth.dto.LoginRequest;
import ru.newfastpizza.auth.dto.RefreshRequest;
import ru.newfastpizza.auth.dto.RegisterRequest;
import ru.newfastpizza.auth.dto.TokenResponse;
import ru.newfastpizza.auth.dto.UserResponse;
import ru.newfastpizza.auth.exception.InvalidCredentialsException;
import ru.newfastpizza.auth.service.AuthService;
import ru.newfastpizza.auth.service.RefreshCookieService;
import ru.newfastpizza.common.security.HeaderNames;

import java.util.UUID;

/** Публичный API регистрации и входа. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Регистрация клиентов, вход всех ролей, обновление токенов")
public class AuthController {

    private final AuthService authService;
    private final RefreshCookieService refreshCookieService;

    @Operation(summary = "Регистрация клиента")
    @PostMapping("/register")
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return withRefreshCookie(HttpStatus.CREATED, authService.register(request));
    }

    @Operation(summary = "Вход (клиент, водитель, администратор)")
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(HttpStatus.OK, authService.login(request));
    }

    @Operation(summary = "Обновление пары токенов",
            description = "Refresh-токен берётся из тела запроса, а если тела нет — из HttpOnly-cookie. "
                    + "Так фронтенд восстанавливает сессию при открытии приложения.")
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody(required = false) RefreshRequest request,
                                                 HttpServletRequest httpRequest) {
        String refreshToken = request != null ? request.refreshToken() : refreshCookieService.read(httpRequest);
        if (refreshToken == null) {
            throw new InvalidCredentialsException("Сессия не найдена, войдите заново");
        }
        return withRefreshCookie(HttpStatus.OK, authService.refresh(refreshToken));
    }

    @Operation(summary = "Выход: удаляет cookie с refresh-токеном")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookieService.clear().toString())
                .build();
    }

    @Operation(summary = "Профиль текущего пользователя", security = @SecurityRequirement(name = "bearerAuth"))
    @GetMapping("/me")
    public UserResponse me(@RequestHeader(HeaderNames.USER_ID) UUID userId) {
        return authService.getProfile(userId);
    }

    private ResponseEntity<TokenResponse> withRefreshCookie(HttpStatus status, TokenResponse tokens) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, refreshCookieService.create(tokens.refreshToken()).toString())
                .body(tokens);
    }
}
