package ru.newfastpizza.cart;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.common.event.DriverAssignedEvent;
import ru.newfastpizza.common.event.DriverReleasedEvent;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.common.exception.ExternalServiceException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Главные сценарии заказов на реальных PostgreSQL и Kafka: оформление, события, отмена,
 * этапы доставки и ограничения целостности.
 */
class OrderFlowIT extends AbstractIntegrationTest {

    private static final String USER = "X-User-Id";
    private static final String ADDRESS = "Нижний Новгород, ул. Большая Покровская, 1";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void stubTrackingService() {
        when(trackingClient.estimate(any())).thenReturn(new DeliveryEstimateResponse(56.33, 44.01, ADDRESS, 3200, 25));
    }

    // ---------- helpers ----------

    private void addToCart(UUID customer, int menuItemId, int quantity) throws Exception {
        mvc.perform(post("/api/cart/items").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("menuItemId", menuItemId, "quantity", quantity))))
                .andExpect(status().isCreated());
    }

    private ResultActions placeOrder(UUID customer) throws Exception {
        Map<String, Object> body = Map.of("phone", "+79990000000", "address", Map.of("text", ADDRESS));
        return mvc.perform(post("/api/orders").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    /** Кладёт две пиццы в корзину и оформляет заказ; возвращает его id. */
    private String createOrder(UUID customer) throws Exception {
        addToCart(customer, 1, 2);
        addToCart(customer, 3, 1);
        String json = placeOrder(customer).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.id");
    }

    private void sendEvent(String topic, String orderId, Object event) throws Exception {
        kafkaTemplate.send(topic, orderId, objectMapper.writeValueAsString(event)).get(10, TimeUnit.SECONDS);
    }

    private void awaitStatus(UUID customer, String orderId, String expected) {
        await().atMost(Duration.ofSeconds(20)).pollInterval(Duration.ofMillis(200)).untilAsserted(() ->
                mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer))
                        .andExpect(jsonPath("$.status").value(expected)));
    }

    private ResultActions stage(String orderId, String stage, UUID driver) throws Exception {
        return mvc.perform(put("/internal/orders/{id}/stage", orderId).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("stage", stage, "driverId", driver.toString()))));
    }

    // ---------- сценарии ----------

    @Test
    @DisplayName("Полный путь заказа: оформление → Kafka → водитель назначен → готовится → в пути → доставлен")
    void fullDeliveryFlow() throws Exception {
        UUID customer = UUID.randomUUID();
        UUID driver = UUID.randomUUID();

        addToCart(customer, 1, 2);
        addToCart(customer, 3, 1);
        String fullAddress = ADDRESS + ", кв. 42";
        Map<String, Object> address = Map.of("text", fullAddress, "latitude", 56.33, "longitude", 44.01);
        Map<String, Object> body = Map.of("phone", "+79990000000", "address", address);
        String created = mvc.perform(post("/api/orders").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.statusLabel").value("принят"))
                .andExpect(jsonPath("$.total").value(1747.0))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.address.text").value(fullAddress))
                .andExpect(jsonPath("$.etaMinutes").value(25))
                .andReturn().getResponse().getContentAsString();
        String orderId = JsonPath.read(created, "$.id");

        mvc.perform(get("/api/cart").header(USER, customer)).andExpect(jsonPath("$.items", hasSize(0)));

        String confirmed = awaitMessage(KafkaTopics.ORDER_CONFIRMED, orderId);
        assertThat((String) JsonPath.read(confirmed, "$.customerId")).isEqualTo(customer.toString());
        assertThat((String) JsonPath.read(confirmed, "$.addressText")).isEqualTo(fullAddress);
        assertThat((Double) JsonPath.read(confirmed, "$.latitude")).isEqualTo(56.33);
        assertThat((Double) JsonPath.read(confirmed, "$.totalAmount")).isEqualTo(1747.0);

        // tracking-service нашёл водителя → событие обновляет заказ
        sendEvent(KafkaTopics.DRIVER_ASSIGNED, orderId,
                new DriverAssignedEvent(UUID.fromString(orderId), UUID.randomUUID(), driver, 30, 4100, Instant.now()));
        awaitStatus(customer, orderId, "ASSIGNED");
        mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer))
                .andExpect(jsonPath("$.statusLabel").value("принят"))
                .andExpect(jsonPath("$.driverId").value(driver.toString()))
                .andExpect(jsonPath("$.etaMinutes").value(30));

        // правило «один активный заказ»
        addToCart(customer, 2, 1);
        placeOrder(customer).andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("активный заказ")));
        mvc.perform(delete("/api/cart").header(USER, customer)).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders/active").header(USER, customer)).andExpect(jsonPath("$.id").value(orderId));

        // водитель принял (Feign из tracking-service) → отмена уже невозможна
        stage(orderId, "PREPARING", driver).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer))
                .andExpect(jsonPath("$.status").value("PREPARING"))
                .andExpect(jsonPath("$.statusLabel").value("готовится"));
        mvc.perform(post("/api/orders/{id}/cancel", orderId).header(USER, customer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("отмена доступна только до принятия водителем")));

        stage(orderId, "ON_THE_WAY", driver).andExpect(status().isNoContent());
        stage(orderId, "DELIVERED", driver).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.statusLabel").value("доставлен"));

        // история и новый заказ после доставки
        mvc.perform(get("/api/orders").header(USER, customer))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(orderId));
        mvc.perform(get("/api/orders/active").header(USER, customer)).andExpect(status().isNotFound());
        createOrder(customer);
    }

    @Test
    @DisplayName("Отмена до принятия водителем: CANCELLED, событие order.cancelled, повтор идемпотентен, статус уже не меняется водителем")
    void cancelBeforeDriverAccepts() throws Exception {
        UUID customer = UUID.randomUUID();
        String orderId = createOrder(customer);

        mvc.perform(post("/api/orders/{id}/cancel", orderId).header(USER, customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.statusLabel").value("отменён"));

        String cancelled = awaitMessage(KafkaTopics.ORDER_CANCELLED, orderId);
        assertThat((String) JsonPath.read(cancelled, "$.orderId")).isEqualTo(orderId);

        mvc.perform(post("/api/orders/{id}/cancel", orderId).header(USER, customer)).andExpect(status().isOk());
        // водитель, не знавший об отмене, пытается принять → 409 (так tracking-service узнаёт об отмене)
        stage(orderId, "PREPARING", UUID.randomUUID()).andExpect(status().isConflict());

        createOrder(customer); // после отмены можно оформить новый заказ
    }

    @Test
    @DisplayName("Поздний order.driver-assigned для уже отменённого заказа игнорируется")
    void lateAssignmentDoesNotResurrectCancelledOrder() throws Exception {
        UUID customer = UUID.randomUUID();
        String orderId = createOrder(customer);
        mvc.perform(post("/api/orders/{id}/cancel", orderId).header(USER, customer)).andExpect(status().isOk());

        sendEvent(KafkaTopics.DRIVER_ASSIGNED, orderId,
                new DriverAssignedEvent(UUID.fromString(orderId), UUID.randomUUID(), UUID.randomUUID(), 30, 4100, Instant.now()));

        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer))
                        .andExpect(jsonPath("$.status").value("CANCELLED"))
                        .andExpect(jsonPath("$.driverId").doesNotExist()));
    }

    @Test
    @DisplayName("order.driver-released: водитель снят с заказа, заказ снова «принят» и ждёт нового водителя")
    void releasedDriverReopensSearch() throws Exception {
        UUID customer = UUID.randomUUID();
        UUID driver = UUID.randomUUID();
        String orderId = createOrder(customer);
        sendEvent(KafkaTopics.DRIVER_ASSIGNED, orderId,
                new DriverAssignedEvent(UUID.fromString(orderId), UUID.randomUUID(), driver, 30, 4100, Instant.now()));
        awaitStatus(customer, orderId, "ASSIGNED");

        sendEvent(KafkaTopics.DRIVER_RELEASED, orderId, new DriverReleasedEvent(UUID.fromString(orderId), driver, Instant.now()));

        awaitStatus(customer, orderId, "CREATED");
        mvc.perform(get("/api/orders/{id}", orderId).header(USER, customer)).andExpect(jsonPath("$.driverId").doesNotExist());
    }

    @Test
    @DisplayName("Чужой заказ недоступен: просмотр и отмена → 404")
    void ordersAreIsolatedBetweenCustomers() throws Exception {
        String orderId = createOrder(UUID.randomUUID());
        UUID stranger = UUID.randomUUID();

        mvc.perform(get("/api/orders/{id}", orderId).header(USER, stranger)).andExpect(status().isNotFound());
        mvc.perform(post("/api/orders/{id}/cancel", orderId).header(USER, stranger)).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders").header(USER, stranger)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Валидация: пустая корзина, нет адреса, неверный телефон → 400")
    void invalidOrderRequests() throws Exception {
        UUID customer = UUID.randomUUID();

        placeOrder(customer).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Корзина пуста"));

        addToCart(customer, 1, 1);
        mvc.perform(post("/api/orders").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"+79990000000\",\"address\":{}}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/orders").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"abc\",\"address\":{\"text\":\"ул. Окская, 1\"}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("tracking-service недоступен: 503, а корзина остаётся нетронутой")
    void trackingServiceOutageKeepsCart() throws Exception {
        UUID customer = UUID.randomUUID();
        addToCart(customer, 1, 2);
        when(trackingClient.estimate(any())).thenThrow(new ExternalServiceException("tracking-service недоступен"));

        placeOrder(customer).andExpect(status().isServiceUnavailable());

        mvc.perform(get("/api/cart").header(USER, customer))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.itemsCount").value(2));
        mvc.perform(get("/api/orders").header(USER, customer)).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Предварительный расчёт: сумма корзины + расстояние и время от tracking-service")
    void estimate() throws Exception {
        UUID customer = UUID.randomUUID();
        addToCart(customer, 1, 2);

        mvc.perform(post("/api/orders/estimate").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("address", Map.of("text", ADDRESS)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemsTotal").value(1098.0))
                .andExpect(jsonPath("$.distanceMeters").value(3200))
                .andExpect(jsonPath("$.etaMinutes").value(25))
                .andExpect(jsonPath("$.latitude").value(56.33));
    }

    @Test
    @DisplayName("Ограничение «один активный заказ» гарантирует и БД (частичный уникальный индекс), а не только код")
    void databaseEnforcesSingleActiveOrder() throws Exception {
        UUID customer = UUID.randomUUID();
        createOrder(customer);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO orders (id, customer_id, status, phone, latitude, longitude, total_amount, created_at, updated_at, version) "
                        + "VALUES (?, ?, 'CREATED', '+79990000000', 1, 1, 10, now(), now(), 0)",
                UUID.randomUUID(), customer))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("Администратор видит заказы всех клиентов (только чтение) и счётчики для обзорной страницы")
    void adminSeesOrdersOfAllCustomers() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        String firstOrder = createOrder(first);
        String secondOrder = createOrder(second);

        mvc.perform(get("/api/admin/orders").param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", org.hamcrest.Matchers.hasItems(firstOrder, secondOrder)))
                .andExpect(jsonPath("$.content[0].phone").value("+79990000000"))
                .andExpect(jsonPath("$.content[0].statusLabel").exists());

        mvc.perform(get("/api/admin/orders/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.active").isNumber())
                .andExpect(jsonPath("$.delivered").isNumber())
                .andExpect(jsonPath("$.cancelled").isNumber());
    }

    @Test
    @DisplayName("Админ: фильтр по статусу, подробности, история и ручная смена статуса (с событием для tracking-service)")
    void adminOrderManagement() throws Exception {
        UUID customer = UUID.randomUUID();
        UUID admin = UUID.randomUUID();
        UUID driver = UUID.randomUUID();
        String orderId = createOrder(customer);
        sendEvent(KafkaTopics.DRIVER_ASSIGNED, orderId,
                new DriverAssignedEvent(UUID.fromString(orderId), UUID.randomUUID(), driver, 30, 4100, Instant.now()));
        awaitStatus(customer, orderId, "ASSIGNED");
        stage(orderId, "PREPARING", driver).andExpect(status().isNoContent());

        mvc.perform(get("/api/admin/orders").param("status", "PREPARING,ON_THE_WAY").param("size", "100"))
                .andExpect(jsonPath("$.content[*].id", org.hamcrest.Matchers.hasItem(orderId)));
        mvc.perform(get("/api/admin/orders").param("status", "DELIVERED").param("size", "100"))
                .andExpect(jsonPath("$.content[*].id", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(orderId))));

        mvc.perform(get("/api/admin/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.driverId").value(driver.toString()))
                .andExpect(jsonPath("$.statusLabel").value("готовится"));

        // «доставлен» из «готовится» запрещён, «в пути» админ выставлять не может
        mvc.perform(patch("/api/admin/orders/{id}/status", orderId).header(USER, admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DELIVERED\"}")).andExpect(status().isConflict());
        mvc.perform(patch("/api/admin/orders/{id}/status", orderId).header(USER, admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"ON_THE_WAY\"}")).andExpect(status().isBadRequest());

        // отмена админом + событие для tracking-service
        mvc.perform(patch("/api/admin/orders/{id}/status", orderId).header(USER, admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\",\"comment\":\"Клиент не отвечает\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        String closed = awaitMessage(KafkaTopics.ORDER_ADMIN_CLOSED, orderId);
        assertThat((String) JsonPath.read(closed, "$.status")).isEqualTo("CANCELLED");

        // история: создан → назначен → готовится → отменён админом
        mvc.perform(get("/api/admin/orders/{id}/history", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].toStatus").value("CREATED"))
                .andExpect(jsonPath("$[0].actor").value("CUSTOMER"))
                .andExpect(jsonPath("$[1].toStatus").value("ASSIGNED"))
                .andExpect(jsonPath("$[2].actor").value("DRIVER"))
                .andExpect(jsonPath("$[3].toStatus").value("CANCELLED"))
                .andExpect(jsonPath("$[3].actor").value("ADMIN"))
                .andExpect(jsonPath("$[3].actorId").value(admin.toString()))
                .andExpect(jsonPath("$[3].comment").value("Клиент не отвечает"));
    }
}
