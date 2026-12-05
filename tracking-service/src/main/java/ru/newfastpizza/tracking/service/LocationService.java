package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.DriverLocation;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Последние позиции водителей в Redis. Ключ живёт {@code app.delivery.location-ttl}:
 * если водитель перестал присылать позицию, он считается офлайн и заказы ему не назначаются.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocationService {

    private static final String KEY_PREFIX = "driver:location:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final DeliveryProperties properties;

    /**
     * Сохраняет позицию водителя.
     *
     * @param driverId  водитель
     * @param latitude  широта
     * @param longitude долгота
     */
    public void save(UUID driverId, double latitude, double longitude) {
        try {
            String json = objectMapper.writeValueAsString(new DriverLocation(latitude, longitude, Instant.now()));
            redisTemplate.opsForValue().set(KEY_PREFIX + driverId, json, properties.locationTtl());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать позицию", e);
        }
    }

    /**
     * @param driverId водитель
     * @return свежая позиция или пусто, если водитель офлайн
     */
    public Optional<DriverLocation> find(UUID driverId) {
        String json = redisTemplate.opsForValue().get(KEY_PREFIX + driverId);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, DriverLocation.class));
        } catch (JsonProcessingException e) {
            log.warn("Повреждена позиция водителя {}", driverId);
            return Optional.empty();
        }
    }
}
