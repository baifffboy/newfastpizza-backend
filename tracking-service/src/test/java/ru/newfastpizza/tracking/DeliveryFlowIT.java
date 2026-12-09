package ru.newfastpizza.tracking;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ru.newfastpizza.common.contract.DeliveryStage;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.event.KafkaTopics;
import ru.newfastpizza.common.event.OrderCancelledEvent;
import ru.newfastpizza.common.event.OrderConfirmedEvent;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.service.DeliveryService;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Главные сценарии tracking-service на реальных PostgreSQL, Redis и Kafka:
 * назначение, принятие и отказ, таймаут, отмена, блокировка и отслеживание клиентом.
 * Заказ «приходит» так же, как в проде, — сообщением в Kafka-топик order.confirmed.
 */
class DeliveryFlowIT extends AbstractIntegrationTest {

    private static final String USER = "X-User-Id";
    // Филиал из миграции: 56.3269, 44.0059
    private static final double NEAR_LAT = 56.3275;
    private static final double NEAR_LON = 44.0065;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private DeliveryService deliveryService;

    // ---------- helpers ----------

    private Driver createDriver(String firstName) {
        Driver driver = new Driver();
        driver.setId(UUID.randomUUID());
        driver.setLogin("drv" + UUID.randomUUID().toString().substring(0, 8));
        driver.setFirstName(firstName);
        driver.setLastName("Тестов");
        driver.setStatus(DriverStatus.AT_BRANCH);
        return driverRepository.save(driver);
    }

    /** Водитель включает приложение: присылает позицию и выходит на линию («свободен»). */
    private void goOnline(Driver driver, double latitude, double longitude) throws Exception {
        mvc.perform(post("/api/driver/location").header(USER, driver.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("latitude", latitude, "longitude", longitude, "status", "FREE"))))
                .andExpect(status().isNoContent());
    }

    private void sendOrderConfirmed(UUID orderId, UUID customerId) throws Exception {
        OrderConfirmedEvent event = new OrderConfirmedEvent(orderId, customerId, "+79990000000", "Нижний Новгород, ул. Окская, 1, кв. 42",
                56.34, 44.02, new BigDecimal("1747.00"), Instant.now());
        kafkaTemplate.send(KafkaTopics.ORDER_CONFIRMED, orderId.toString(), objectMapper.writeValueAsString(event)).get(10, TimeUnit.SECONDS);
    }

    private Delivery awaitDelivery(UUID orderId, DeliveryStatus expected) {
        return await().atMost(Duration.ofSeconds(25)).pollInterval(Duration.ofMillis(200))
                .until(() -> deliveryRepository.findByOrderId(orderId).filter(d -> d.getStatus() == expected), Optional::isPresent)
                .orElseThrow();
    }

    private String deliveryIdOf(Driver driver) throws Exception {
        String body = mvc.perform(get("/api/driver/deliveries/current").header(USER, driver.getId()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    // ---------- сценарии ----------

    @Test
    @DisplayName("Позднее подтверждение не создаёт доставку для закрытого заказа")
    void lateConfirmationDoesNotCreateDeliveryForClosedOrder() {
        UUID cancelledByCustomer = UUID.randomUUID();
        UUID cancelledByAdmin = UUID.randomUUID();
        deliveryService.cancelFromEvent(cancelledByCustomer);
        deliveryService.closeByAdmin(cancelledByAdmin, "CANCELLED");

        for (UUID orderId : List.of(cancelledByCustomer, cancelledByAdmin)) {
            OrderConfirmedEvent event = new OrderConfirmedEvent(orderId, UUID.randomUUID(), "+79990000000", null,
                    56.34, 44.02, BigDecimal.TEN, Instant.now());
            assertThat(deliveryService.createFromEvent(event)).isEmpty();
            assertThat(deliveryRepository.findByOrderId(orderId)).isEmpty();
        }
    }

    @Test
    @DisplayName("Заказ достаётся ближайшему свободному водителю и проходит весь путь до «доставлен»")
    void orderIsAssignedToNearestDriverAndDelivered() throws Exception {
        Driver near = createDriver("Ближний");
        Driver far = createDriver("Дальний");
        goOnline(near, NEAR_LAT, NEAR_LON);
        goOnline(far, 56.45, 44.30);
        UUID orderId = UUID.randomUUID();
        UUID customer = UUID.randomUUID();

        sendOrderConfirmed(orderId, customer);

        // назначение
        Delivery assigned = awaitDelivery(orderId, DeliveryStatus.ASSIGNED);
        assertThat(assigned.getDriverId()).isEqualTo(near.getId());
        assertThat(assigned.getEtaMinutes()).isGreaterThanOrEqualTo(15);
        String assignedEvent = awaitMessage(KafkaTopics.DRIVER_ASSIGNED, orderId.toString());
        assertThat((String) JsonPath.read(assignedEvent, "$.driverId")).isEqualTo(near.getId().toString());

        // водитель видит заказ (телефон, адрес, маршрут), дальний — нет
        mvc.perform(get("/api/driver/deliveries/current").header(USER, near.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.customerPhone").value("+79990000000"))
                .andExpect(jsonPath("$.addressText").value("Нижний Новгород, ул. Окская, 1, кв. 42"))
                .andExpect(jsonPath("$.route", hasSize(2)));
        mvc.perform(get("/api/driver/deliveries/current").header(USER, far.getId())).andExpect(status().isNoContent());
        String deliveryId = deliveryIdOf(near);

        // клиент до принятия водителем курьера и маршрут не видит
        mvc.perform(get("/api/tracking/orders/{id}", orderId).header(USER, customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"))
                .andExpect(jsonPath("$.driver").isEmpty())
                .andExpect(jsonPath("$.route", hasSize(0)));

        // водитель принимает: cart-service уведомляется синхронно
        mvc.perform(post("/api/driver/deliveries/{id}/accept", deliveryId).header(USER, near.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"));
        verify(orderClient).updateStage(orderId, new DeliveryStageRequest(DeliveryStage.PREPARING, near.getId()));

        // нельзя «освободиться» посреди доставки
        mvc.perform(put("/api/driver/status").header(USER, near.getId()).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"FREE\"}"))
                .andExpect(status().isConflict());

        // теперь клиент видит курьера, его позицию и маршрут; чужой клиент — нет
        mvc.perform(get("/api/tracking/orders/{id}", orderId).header(USER, customer))
                .andExpect(jsonPath("$.status").value("PREPARING"))
                .andExpect(jsonPath("$.driver.firstName").value("Ближний"))
                .andExpect(jsonPath("$.driver.location.latitude").value(NEAR_LAT))
                .andExpect(jsonPath("$.driver.location.longitude").value(NEAR_LON))
                .andExpect(jsonPath("$.route", hasSize(2)))
                .andExpect(jsonPath("$.branch.latitude").value(56.3269))
                .andExpect(jsonPath("$.destination.latitude").value(56.34))
                .andExpect(jsonPath("$.etaMinutes").isNumber());
        mvc.perform(get("/api/tracking/orders/{id}", orderId).header(USER, UUID.randomUUID())).andExpect(status().isNotFound());

        // забрал → «в пути»
        mvc.perform(post("/api/driver/deliveries/{id}/pickup", deliveryId).header(USER, near.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ON_THE_WAY"));
        mvc.perform(get("/api/driver/me").header(USER, near.getId()))
                .andExpect(jsonPath("$.status").value("ON_ROUTE"))
                .andExpect(jsonPath("$.statusLabel").value("в пути"));

        // вручил → снова свободен
        mvc.perform(post("/api/driver/deliveries/{id}/complete", deliveryId).header(USER, near.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));
        mvc.perform(get("/api/driver/me").header(USER, near.getId())).andExpect(jsonPath("$.status").value("FREE"));
        mvc.perform(get("/api/driver/deliveries/current").header(USER, near.getId())).andExpect(status().isNoContent());

        InOrder stages = inOrder(orderClient);
        stages.verify(orderClient).updateStage(orderId, new DeliveryStageRequest(DeliveryStage.PREPARING, near.getId()));
        stages.verify(orderClient).updateStage(orderId, new DeliveryStageRequest(DeliveryStage.ON_THE_WAY, near.getId()));
        stages.verify(orderClient).updateStage(orderId, new DeliveryStageRequest(DeliveryStage.DELIVERED, near.getId()));
    }

    @Test
    @DisplayName("Отказ водителя: заказ возвращается в очередь, отказавшему повторно не назначается, достаётся следующему")
    void declinedOrderGoesToAnotherDriver() throws Exception {
        Driver first = createDriver("Первый");
        goOnline(first, NEAR_LAT, NEAR_LON);
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.ASSIGNED);

        mvc.perform(post("/api/driver/deliveries/{id}/decline", deliveryIdOf(first)).header(USER, first.getId()))
                .andExpect(status().isNoContent());

        String released = awaitMessage(KafkaTopics.DRIVER_RELEASED, orderId.toString());
        assertThat((String) JsonPath.read(released, "$.driverId")).isEqualTo(first.getId().toString());
        Delivery pending = awaitDelivery(orderId, DeliveryStatus.PENDING);
        assertThat(pending.getRejectedDriverIds()).contains(first.getId());

        // единственный онлайн-водитель отказался — заказ ждёт и ему не возвращается
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(deliveryRepository.findByOrderId(orderId).orElseThrow().getStatus()).isEqualTo(DeliveryStatus.PENDING));

        // появился другой водитель → заказ уходит ему
        Driver second = createDriver("Второй");
        goOnline(second, 56.40, 44.20);
        assertThat(awaitDelivery(orderId, DeliveryStatus.ASSIGNED).getDriverId()).isEqualTo(second.getId());
    }

    @Test
    @DisplayName("Водитель не ответил за отведённое время (в тестах 15 с): назначение снимается, в Kafka уходит order.driver-released")
    void unansweredAssignmentTimesOut() throws Exception {
        Driver silent = createDriver("Молчун");
        goOnline(silent, NEAR_LAT, NEAR_LON);
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.ASSIGNED);

        String released = awaitMessage(KafkaTopics.DRIVER_RELEASED, orderId.toString());

        assertThat((String) JsonPath.read(released, "$.driverId")).isEqualTo(silent.getId().toString());
        assertThat(awaitDelivery(orderId, DeliveryStatus.PENDING).getRejectedDriverIds()).contains(silent.getId());
        mvc.perform(get("/api/driver/deliveries/current").header(USER, silent.getId())).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Клиент успел отменить заказ (cart-service ответил 409): водителю отказ, доставка закрыта, водитель свободен")
    void acceptOfCancelledOrderIsRejected() throws Exception {
        Driver driver = createDriver("Опоздавший");
        goOnline(driver, NEAR_LAT, NEAR_LON);
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.ASSIGNED);
        String deliveryId = deliveryIdOf(driver);
        doThrow(new ConflictException("Недопустимый переход статуса заказа")).when(orderClient).updateStage(any(), any());

        mvc.perform(post("/api/driver/deliveries/{id}/accept", deliveryId).header(USER, driver.getId()))
                .andExpect(status().isConflict());

        // откат транзакции не должен «съесть» закрытие доставки (noRollbackFor)
        assertThat(deliveryRepository.findByOrderId(orderId).orElseThrow().getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        mvc.perform(get("/api/driver/deliveries/current").header(USER, driver.getId())).andExpect(status().isNoContent());
        mvc.perform(get("/api/driver/me").header(USER, driver.getId())).andExpect(jsonPath("$.status").value("FREE"));
    }

    @Test
    @DisplayName("order.cancelled отменяет доставку, которая ещё ищет водителя")
    void cancelEventCancelsPendingDelivery() throws Exception {
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.PENDING);

        kafkaTemplate.send(KafkaTopics.ORDER_CANCELLED, orderId.toString(),
                objectMapper.writeValueAsString(new OrderCancelledEvent(orderId, Instant.now()))).get(10, TimeUnit.SECONDS);

        awaitDelivery(orderId, DeliveryStatus.CANCELLED);
    }

    @Test
    @DisplayName("Дубликат order.confirmed (доставка at-least-once) не создаёт вторую доставку")
    void duplicateConfirmedEventIsIdempotent() throws Exception {
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.PENDING);

        sendOrderConfirmed(orderId, UUID.randomUUID());

        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(deliveryRepository.findAll()).hasSize(1));
    }

    @Test
    @DisplayName("Водитель без свежей позиции (офлайн) заказ не получает, а как только присылает позицию — получает")
    void offlineDriverGetsNoOrdersUntilItSendsLocation() throws Exception {
        Driver driver = createDriver("Офлайн");
        driver.setStatus(DriverStatus.FREE);
        driverRepository.save(driver);
        UUID orderId = UUID.randomUUID();

        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.PENDING);
        await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(deliveryRepository.findByOrderId(orderId).orElseThrow().getStatus()).isEqualTo(DeliveryStatus.PENDING));

        goOnline(driver, NEAR_LAT, NEAR_LON);

        assertThat(awaitDelivery(orderId, DeliveryStatus.ASSIGNED).getDriverId()).isEqualTo(driver.getId());
    }

    @Test
    @DisplayName("Блокировка: водитель теряет доступ и заказы, auth-service уведомляется; после разблокировки заказ достаётся ему")
    void blockedDriverGetsNoOrders() throws Exception {
        Driver driver = createDriver("Заблокированный");
        goOnline(driver, NEAR_LAT, NEAR_LON);

        mvc.perform(post("/api/admin/drivers/{id}/block", driver.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(true));
        verify(authClient).block(driver.getId());
        mvc.perform(get("/api/driver/me").header(USER, driver.getId())).andExpect(status().isForbidden());
        mvc.perform(post("/api/driver/location").header(USER, driver.getId()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"latitude\":56.3,\"longitude\":44.0}")).andExpect(status().isForbidden());

        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.PENDING);
        await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(deliveryRepository.findByOrderId(orderId).orElseThrow().getStatus()).isEqualTo(DeliveryStatus.PENDING));

        mvc.perform(post("/api/admin/drivers/{id}/unblock", driver.getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(false));
        verify(authClient).unblock(driver.getId());
        goOnline(driver, NEAR_LAT, NEAR_LON);

        assertThat(awaitDelivery(orderId, DeliveryStatus.ASSIGNED).getDriverId()).isEqualTo(driver.getId());
    }

    @Test
    @DisplayName("Водителя, который уже везёт заказ, заблокировать нельзя (409) — и auth-service не трогаем")
    void driverWithActiveDeliveryCannotBeBlocked() throws Exception {
        Driver driver = createDriver("Занятой");
        goOnline(driver, NEAR_LAT, NEAR_LON);
        UUID orderId = UUID.randomUUID();
        sendOrderConfirmed(orderId, UUID.randomUUID());
        awaitDelivery(orderId, DeliveryStatus.ASSIGNED);
        mvc.perform(post("/api/driver/deliveries/{id}/accept", deliveryIdOf(driver)).header(USER, driver.getId()))
                .andExpect(status().isOk());

        mvc.perform(post("/api/admin/drivers/{id}/block", driver.getId())).andExpect(status().isConflict());

        verify(authClient, never()).block(any());
        assertThat(driverRepository.findById(driver.getId()).orElseThrow().isBlocked()).isFalse();
    }

    @Test
    @DisplayName("Запросы водителя без X-User-Id (минуя шлюз) → 401")
    void identityHeaderIsRequired() throws Exception {
        mvc.perform(get("/api/driver/me")).andExpect(status().isUnauthorized());
    }
}
