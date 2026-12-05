package ru.newfastpizza.auth.service;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import ru.newfastpizza.auth.config.JwtProperties;
import ru.newfastpizza.auth.exception.InvalidCredentialsException;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.common.security.Role;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "bmV3ZmFzdHBpenphLWRldi1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMtbWluaW11bQ==";

    private final JwtService jwtService =
            new JwtService(new JwtProperties(SECRET, Duration.ofMinutes(15), Duration.ofDays(7)));

    private User user() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setLogin("ivan");
        user.setRole(Role.CUSTOMER);
        return user;
    }

    @Test
    void refreshTokenIsParsedBackToSameSubject() {
        User user = user();
        Claims claims = jwtService.parseRefreshToken(jwtService.generateRefreshToken(user));
        assertEquals(user.getId().toString(), claims.getSubject());
    }

    @Test
    void accessTokenIsRejectedAsRefreshToken() {
        String access = jwtService.generateAccessToken(user());
        assertThrows(InvalidCredentialsException.class, () -> jwtService.parseRefreshToken(access));
    }

    @Test
    void garbageTokenIsRejected() {
        assertThrows(InvalidCredentialsException.class, () -> jwtService.parseRefreshToken("not-a-jwt"));
    }
}
