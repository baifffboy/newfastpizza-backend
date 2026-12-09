package ru.newfastpizza.tracking;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.client.OrderClient;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverApplicationRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Основа интеграционных тестов tracking-service: настоящие PostgreSQL, Redis и Kafka в Docker (по одному на модуль).
 * Заменены только вызовы других сервисов — {@link AuthClient} и {@link OrderClient}. Ключа Яндекса в тестах нет,
 * поэтому маршруты считаются по прямой. Без Docker тесты пропускаются.
 * <p>
 * Тайминги ускорены: повтор назначения раз в секунду, ожидание ответа водителя — 15 секунд (с запасом на медленный CI).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
public abstract class AbstractIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
    static final KafkaContainer KAFKA = new KafkaContainer(DockerImageName.parse("apache/kafka:3.9.0"))
            .withEnv("KAFKA_LISTENERS", "PLAINTEXT://:9092,BROKER://:9093,CONTROLLER://:9094");

    static {
        POSTGRES.start();
        REDIS.start();
        KAFKA.start();
    }

    @MockitoBean
    protected AuthClient authClient;
    @MockitoBean
    protected OrderClient orderClient;

    @Autowired
    protected DeliveryRepository deliveryRepository;
    @Autowired
    protected DriverRepository driverRepository;
    @Autowired
    protected DriverApplicationRepository applicationRepository;
    @Autowired
    private StringRedisTemplate redisTemplate;

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
        registry.add("app.delivery.retry-interval", () -> "PT1S");
        registry.add("app.delivery.assignment-timeout", () -> "PT15S");
        // тесты не должны зависеть от ключей Яндекса на машине разработчика
        registry.add("app.yandex.routing-api-key", () -> "");
        registry.add("app.yandex.geocoder-api-key", () -> "");
    }

    /** Тесты делят одни контейнеры, поэтому перед каждым — чистое состояние (иначе чужие «свободные» водители перехватят заказ). */
    @BeforeEach
    void cleanState() {
        deliveryRepository.deleteAll();
        driverRepository.deleteAll();
        applicationRepository.deleteAll();
        Set<String> keys = redisTemplate.keys("driver:location:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    /**
     * Ждёт сообщение в топике с заданным ключом (читает топик с начала отдельным consumer-ом).
     *
     * @param topic топик
     * @param key   ключ сообщения (в нашей системе — id заказа)
     * @return значение сообщения (JSON)
     */
    protected static String awaitMessage(String topic, String key) {
        Map<String, Object> props = new HashMap<>();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(topic));
            AtomicReference<String> found = new AtomicReference<>();
            await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(100)).pollInSameThread().untilAsserted(() -> {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(300))) {
                    if (key.equals(record.key())) {
                        found.set(record.value());
                    }
                }
                assertThat(found.get()).as("сообщение в топике %s с ключом %s", topic, key).isNotNull();
            });
            return found.get();
        }
    }
}
