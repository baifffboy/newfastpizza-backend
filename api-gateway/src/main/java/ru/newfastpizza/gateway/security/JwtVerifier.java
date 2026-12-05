package ru.newfastpizza.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;
import ru.newfastpizza.gateway.config.GatewayProperties;

import javax.crypto.SecretKey;
import java.util.Optional;

/** Проверка подписи и срока действия access-токена. */
@Component
public class JwtVerifier {

    private final SecretKey key;

    public JwtVerifier(GatewayProperties props) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(props.jwt().secret()));
    }

    /**
     * @param token JWT из заголовка Authorization
     * @return данные пользователя, если токен — валидный access-токен; иначе пусто
     */
    public Optional<AuthenticatedUser> verify(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!"access".equals(claims.get("type", String.class))) {
                return Optional.empty();
            }
            return Optional.of(new AuthenticatedUser(claims.getSubject(), claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /**
     * @param userId идентификатор пользователя (claim sub)
     * @param role   роль: CUSTOMER, DRIVER или ADMIN
     */
    public record AuthenticatedUser(String userId, String role) {
    }
}
