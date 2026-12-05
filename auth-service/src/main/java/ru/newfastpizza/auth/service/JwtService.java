package ru.newfastpizza.auth.service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import ru.newfastpizza.auth.config.JwtProperties;
import ru.newfastpizza.auth.exception.InvalidCredentialsException;
import ru.newfastpizza.auth.model.User;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

/** Выпуск и проверка JWT (HS256). */
@Service
public class JwtService {

    static final String CLAIM_ROLE = "role";
    static final String CLAIM_TYPE = "type";
    static final String TYPE_ACCESS = "access";
    static final String TYPE_REFRESH = "refresh";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
    }

    /**
     * @param user пользователь
     * @return access-токен
     */
    public String generateAccessToken(User user) {
        return generate(user, TYPE_ACCESS, properties.accessTtl().toMillis());
    }

    /**
     * @param user пользователь
     * @return refresh-токен
     */
    public String generateRefreshToken(User user) {
        return generate(user, TYPE_REFRESH, properties.refreshTtl().toMillis());
    }

    /**
     * Проверяет подпись, срок и тип refresh-токена.
     *
     * @param token refresh-токен
     * @return claims токена
     * @throws InvalidCredentialsException если токен недействителен или имеет другой тип
     */
    public Claims parseRefreshToken(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            if (!TYPE_REFRESH.equals(claims.get(CLAIM_TYPE, String.class))) {
                throw new InvalidCredentialsException("Ожидается refresh-токен");
            }
            return claims;
        } catch (JwtException | IllegalArgumentException e) {
            throw new InvalidCredentialsException("Недействительный токен");
        }
    }

    /** @return время жизни access-токена, секунд */
    public long accessTtlSeconds() {
        return properties.accessTtl().toSeconds();
    }

    private String generate(User user, String type, long ttlMillis) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim("login", user.getLogin())
                .claim(CLAIM_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(ttlMillis)))
                .signWith(key)
                .compact();
    }
}
