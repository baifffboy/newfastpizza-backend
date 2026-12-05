package ru.newfastpizza.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.newfastpizza.gateway.config.GatewayProperties;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class JwtVerifierTest {

    static final String SECRET = "bmV3ZmFzdHBpenphLWRldi1vbmx5LXNlY3JldC1rZXktMzItYnl0ZXMtbWluaW11bQ==";
    static final String OTHER_SECRET = "b3RoZXItc2VjcmV0LW90aGVyLXNlY3JldC1vdGhlci1zZWNyZXQtMzItYnl0ZXM=";

    private final JwtVerifier verifier = new JwtVerifier(new GatewayProperties(new GatewayProperties.Jwt(SECRET), null, null));

    static String token(String secret, String type, String role, Instant expiresAt) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        return Jwts.builder()
                .subject("user-1")
                .claim("role", role)
                .claim("type", type)
                .issuedAt(Date.from(Instant.now().minusSeconds(60)))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }

    @Test
    @DisplayName("Валидный access-токен → id и роль пользователя")
    void validAccessToken() {
        String token = token(SECRET, "access", "CUSTOMER", Instant.now().plusSeconds(300));

        Optional<JwtVerifier.AuthenticatedUser> user = verifier.verify(token);

        assertThat(user).isPresent();
        assertThat(user.get().userId()).isEqualTo("user-1");
        assertThat(user.get().role()).isEqualTo("CUSTOMER");
    }

    @Test
    @DisplayName("Refresh-токен нельзя использовать как access")
    void refreshTokenIsRejected() {
        assertThat(verifier.verify(token(SECRET, "refresh", "CUSTOMER", Instant.now().plusSeconds(300)))).isEmpty();
    }

    @Test
    @DisplayName("Истёкший токен отклоняется")
    void expiredTokenIsRejected() {
        assertThat(verifier.verify(token(SECRET, "access", "CUSTOMER", Instant.now().minusSeconds(10)))).isEmpty();
    }

    @Test
    @DisplayName("Токен, подписанный другим секретом, отклоняется")
    void foreignSignatureIsRejected() {
        assertThat(verifier.verify(token(OTHER_SECRET, "access", "ADMIN", Instant.now().plusSeconds(300)))).isEmpty();
    }

    @Test
    @DisplayName("Мусор вместо токена отклоняется без исключения")
    void garbageIsRejected() {
        assertThat(verifier.verify("not-a-jwt")).isEmpty();
        assertThat(verifier.verify("")).isEmpty();
    }
}
