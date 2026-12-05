package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.DriverLocation;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LocationServiceTest {

    private static final UUID DRIVER = UUID.randomUUID();
    private static final String KEY = "driver:location:" + DRIVER;

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private LocationService service;

    @BeforeEach
    void setUp() {
        DeliveryProperties properties = new DeliveryProperties(15, Duration.ofSeconds(60), Duration.ofSeconds(90), 25, 1.3);
        service = new LocationService(redisTemplate, objectMapper, properties);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("Позиция пишется в Redis с TTL: без обновлений водитель сам станет «офлайн»")
    void saveWritesWithTtl() {
        service.save(DRIVER, 56.3, 44.0);

        verify(valueOperations).set(eq(KEY), contains("56.3"), eq(Duration.ofSeconds(90)));
    }

    @Test
    @DisplayName("Сохранённая позиция читается обратно")
    void findReturnsStoredLocation() throws Exception {
        String json = objectMapper.writeValueAsString(new DriverLocation(56.3, 44.0, Instant.now()));
        when(valueOperations.get(KEY)).thenReturn(json);

        Optional<DriverLocation> location = service.find(DRIVER);

        assertThat(location).isPresent();
        assertThat(location.get().latitude()).isEqualTo(56.3);
        assertThat(location.get().longitude()).isEqualTo(44.0);
    }

    @Test
    @DisplayName("Нет ключа (TTL истёк) → пусто")
    void expiredLocationIsEmpty() {
        when(valueOperations.get(KEY)).thenReturn(null);

        assertThat(service.find(DRIVER)).isEmpty();
    }

    @Test
    @DisplayName("Повреждённое значение в Redis не роняет сервис")
    void corruptedValueIsEmpty() {
        when(valueOperations.get(KEY)).thenReturn("{not json");

        assertThat(service.find(DRIVER)).isEmpty();
    }
}
