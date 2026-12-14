package ru.newfastpizza.auth.service;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.util.WebUtils;
import ru.newfastpizza.auth.config.JwtProperties;
import ru.newfastpizza.auth.config.RefreshCookieProperties;

/**
 * HttpOnly-cookie с refresh-токеном. JavaScript на странице токен не видит (защита от кражи через XSS),
 * а браузер сам присылает его при открытии приложения — так сессия переживает перезагрузку страницы.
 */
@Component
@RequiredArgsConstructor
public class RefreshCookieService {

    private final RefreshCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    /**
     * @param refreshToken выданный refresh-токен
     * @return cookie со сроком жизни, равным сроку жизни токена
     */
    public ResponseCookie create(String refreshToken) {
        return base(refreshToken)
                .maxAge(jwtProperties.refreshTtl())
                .build();
    }

    /** @return cookie, которая удаляет сохранённый токен в браузере (выход) */
    public ResponseCookie clear() {
        return base("")
                .maxAge(0)
                .build();
    }

    /**
     * @param request входящий запрос
     * @return refresh-токен из cookie или {@code null}, если cookie нет
     */
    public String read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, cookieProperties.name());
        return cookie != null && StringUtils.hasText(cookie.getValue()) ? cookie.getValue() : null;
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(cookieProperties.name(), value)
                .httpOnly(true)
                .secure(cookieProperties.secure())
                .sameSite(cookieProperties.sameSite())
                .path(cookieProperties.path());
    }
}
