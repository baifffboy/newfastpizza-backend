package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.newfastpizza.common.contract.DeliveryStage;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.event.OrderConfirmedEvent;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.ExternalServiceException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.tracking.client.OrderClient;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.dto.RouteInfo;
import ru.newfastpizza.tracking.exception.DriverBusyException;
import ru.newfastpizza.tracking.mapper.DeliveryMapper;
import ru.newfastpizza.tracking.model.Branch;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    private static final UUID DRIVER = UUID.randomUUID();

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private BranchService branchService;
    @Mock
    private RoutingService routingService;
    @Mock
    private DeliveryEstimateService estimateService;
    @Mock
    private OrderClient orderClient;
    @Mock
    private TrackingEventPublisher eventPublisher;

    @Mock
    private JdbcTemplate jdbc;

    private DeliveryService deliveryService;

    @BeforeEach
    void setUp() {
        DeliveryProperties properties = new DeliveryProperties(15, Duration.ofSeconds(60), Duration.ofSeconds(90), 25, 1.3);
        deliveryService = new DeliveryService(deliveryRepository, driverRepository, branchService, routingService,
                estimateService, orderClient, eventPublisher, new DeliveryMapper(new ObjectMapper()), properties, jdbc);
    }

    private Delivery delivery(DeliveryStatus status, UUID driverId) {
        Delivery delivery = new Delivery();
        delivery.setId(UUID.randomUUID());
        delivery.setOrderId(UUID.randomUUID());
        delivery.setCustomerId(UUID.randomUUID());
        delivery.setDriverId(driverId);
        delivery.setStatus(status);
        delivery.setLatitude(56.34);
        delivery.setLongitude(44.02);
        delivery.setCustomerPhone("+79990000000");
        delivery.setTotalAmount(new BigDecimal("1747.00"));
        return delivery;
    }

    private void stubLock(Delivery delivery) {
        when(deliveryRepository.findByIdForUpdate(delivery.getId())).thenReturn(Optional.of(delivery));
    }

    // ---------- создание и отмена по событиям ----------

    @Test
    @DisplayName("order.confirmed: создаётся доставка PENDING с маршрутом и временем")
    void createsPendingDeliveryFromEvent() {
        UUID orderId = UUID.randomUUID();
        OrderConfirmedEvent event = new OrderConfirmedEvent(orderId, UUID.randomUUID(), "+79990000000", "Адрес",
                56.34, 44.02, new BigDecimal("1747.00"), Instant.now());
        Branch branch = new Branch();
        branch.setLatitude(56.3269);
        branch.setLongitude(44.0059);
        RouteInfo route = new RouteInfo(3200, 600, List.of(new double[]{56.3269, 44.0059}, new double[]{56.34, 44.02}), false);
        when(deliveryRepository.findByOrderId(orderId)).thenReturn(Optional.empty());
        when(branchService.get()).thenReturn(branch);
        when(routingService.buildRoute(56.3269, 44.0059, 56.34, 44.02)).thenReturn(route);
        when(estimateService.etaMinutes(route)).thenReturn(25);
        when(deliveryRepository.save(any(Delivery.class))).thenAnswer(invocation -> {
            Delivery saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        Optional<UUID> id = deliveryService.createFromEvent(event);

        ArgumentCaptor<Delivery> captor = ArgumentCaptor.forClass(Delivery.class);
        verify(deliveryRepository).save(captor.capture());
        Delivery saved = captor.getValue();
        assertThat(id).contains(saved.getId());
        assertThat(saved.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(saved.getOrderId()).isEqualTo(orderId);
        assertThat(saved.getEtaMinutes()).isEqualTo(25);
        assertThat(saved.getDistanceMeters()).isEqualTo(3200);
        assertThat(saved.getRoutePolyline()).isEqualTo("[[56.3269,44.0059],[56.34,44.02]]");
    }

    @Test
    @DisplayName("Повторная доставка того же события (at-least-once) не создаёт дубль")
    void duplicateEventIsIgnored() {
        UUID orderId = UUID.randomUUID();
        when(deliveryRepository.findByOrderId(orderId)).thenReturn(Optional.of(delivery(DeliveryStatus.PENDING, null)));

        Optional<UUID> id = deliveryService.createFromEvent(new OrderConfirmedEvent(orderId, UUID.randomUUID(), "+7", "a",
                56.34, 44.02, BigDecimal.TEN, Instant.now()));

        assertThat(id).isEmpty();
        verify(deliveryRepository, never()).save(any());
    }

    @Test
    @DisplayName("Отмена клиентом: ожидающая и назначенная доставки отменяются, принятая — нет")
    void cancelEventAffectsOnlyNotYetAcceptedDeliveries() {
        Delivery pending = delivery(DeliveryStatus.PENDING, null);
        Delivery assigned = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        Delivery preparing = delivery(DeliveryStatus.PREPARING, DRIVER);
        when(deliveryRepository.findByOrderIdForUpdate(pending.getOrderId())).thenReturn(Optional.of(pending));
        when(deliveryRepository.findByOrderIdForUpdate(assigned.getOrderId())).thenReturn(Optional.of(assigned));
        when(deliveryRepository.findByOrderIdForUpdate(preparing.getOrderId())).thenReturn(Optional.of(preparing));

        deliveryService.cancelFromEvent(pending.getOrderId());
        deliveryService.cancelFromEvent(assigned.getOrderId());
        deliveryService.cancelFromEvent(preparing.getOrderId());

        assertThat(pending.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        assertThat(assigned.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        assertThat(preparing.getStatus()).isEqualTo(DeliveryStatus.PREPARING);
    }

    // ---------- accept ----------

    @Test
    @DisplayName("Водитель принимает заказ: cart-service уведомляется синхронно, доставка → PREPARING")
    void driverAcceptsDelivery() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        stubLock(delivery);

        DeliveryResponse response = deliveryService.accept(DRIVER, delivery.getId());

        assertThat(response.status()).isEqualTo(DeliveryStatus.PREPARING);
        verify(orderClient).updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.PREPARING, DRIVER));
    }

    @Test
    @DisplayName("Клиент уже отменил заказ (cart-service ответил 409): доставка закрывается, водитель получает 409")
    void acceptOfAlreadyCancelledOrderCancelsDelivery() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        stubLock(delivery);
        doThrow(new ConflictException("Недопустимый переход")).when(orderClient).updateStage(any(), any());

        assertThatThrownBy(() -> deliveryService.accept(DRIVER, delivery.getId())).isInstanceOf(ConflictException.class);

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
    }

    @Test
    @DisplayName("Чужую доставку принять нельзя: 404 и cart-service не вызывается")
    void foreignDeliveryIsNotFound() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, UUID.randomUUID());
        stubLock(delivery);

        assertThatThrownBy(() -> deliveryService.accept(DRIVER, delivery.getId())).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(orderClient);
    }

    @Test
    @DisplayName("Принять можно только назначенную доставку")
    void acceptRequiresAssignedStatus() {
        Delivery delivery = delivery(DeliveryStatus.PREPARING, DRIVER);
        stubLock(delivery);

        assertThatThrownBy(() -> deliveryService.accept(DRIVER, delivery.getId())).isInstanceOf(ConflictException.class);
        verifyNoInteractions(orderClient);
    }

    // ---------- decline / timeout ----------

    @Test
    @DisplayName("Отказ: доставка снова в очереди, водитель в списке отказавшихся, в Kafka уходит order.driver-released")
    void declineReturnsDeliveryToQueue() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        stubLock(delivery);

        deliveryService.decline(DRIVER, delivery.getId());

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(delivery.getDriverId()).isNull();
        assertThat(delivery.getRejectedDriverIds()).contains(DRIVER);
        verify(eventPublisher).publishReleased(delivery.getOrderId(), DRIVER);
    }

    @Test
    @DisplayName("После принятия отказаться нельзя")
    void declineAfterAcceptIsRejected() {
        Delivery delivery = delivery(DeliveryStatus.PREPARING, DRIVER);
        stubLock(delivery);

        assertThatThrownBy(() -> deliveryService.decline(DRIVER, delivery.getId())).isInstanceOf(ConflictException.class);
        verify(eventPublisher, never()).publishReleased(any(), any());
    }

    @Test
    @DisplayName("Водитель не ответил вовремя: доставка возвращается в очередь")
    void timedOutAssignmentIsReleased() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        when(deliveryRepository.findByStatusAndAssignedAtBefore(eq(DeliveryStatus.ASSIGNED), any(Instant.class)))
                .thenReturn(List.of(delivery));

        int released = deliveryService.releaseTimedOut();

        assertThat(released).isEqualTo(1);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        assertThat(delivery.getRejectedDriverIds()).contains(DRIVER);
        verify(eventPublisher).publishReleased(delivery.getOrderId(), DRIVER);
    }

    // ---------- pickup / complete ----------

    @Test
    @DisplayName("Забрал заказ: доставка ON_THE_WAY, водитель получает статус «в пути»")
    void pickupMovesDriverOnRoute() {
        Delivery delivery = delivery(DeliveryStatus.PREPARING, DRIVER);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setStatus(DriverStatus.FREE);
        stubLock(delivery);
        when(driverRepository.findById(DRIVER)).thenReturn(Optional.of(driver));

        deliveryService.pickup(DRIVER, delivery.getId());

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ON_THE_WAY);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.ON_ROUTE);
        verify(orderClient).updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.ON_THE_WAY, DRIVER));
    }

    @Test
    @DisplayName("cart-service недоступен при pickup: локальное состояние не меняется, ошибка уходит наверх")
    void pickupFailureLeavesStateUntouched() {
        Delivery delivery = delivery(DeliveryStatus.PREPARING, DRIVER);
        stubLock(delivery);
        doThrow(new ExternalServiceException("cart-service down")).when(orderClient).updateStage(any(), any());

        assertThatThrownBy(() -> deliveryService.pickup(DRIVER, delivery.getId())).isInstanceOf(ExternalServiceException.class);

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PREPARING);
        verifyNoInteractions(driverRepository);
    }

    @Test
    @DisplayName("Заказ вручён: доставка DELIVERED, водитель снова «свободен»")
    void completeFreesDriver() {
        Delivery delivery = delivery(DeliveryStatus.ON_THE_WAY, DRIVER);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setStatus(DriverStatus.ON_ROUTE);
        stubLock(delivery);
        when(driverRepository.findById(DRIVER)).thenReturn(Optional.of(driver));

        deliveryService.complete(DRIVER, delivery.getId());

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.DELIVERED);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.FREE);
        verify(orderClient).updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.DELIVERED, DRIVER));
    }

    // ---------- блокировка водителя ----------

    @Test
    @DisplayName("Блокировка: ещё не принятая доставка возвращается в очередь")
    void blockReleasesUnacceptedDelivery() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, DRIVER);
        when(deliveryRepository.findFirstByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(Optional.of(delivery));

        deliveryService.releaseBeforeBlock(DRIVER);

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        verify(eventPublisher).publishReleased(delivery.getOrderId(), DRIVER);
    }

    @Test
    @DisplayName("Блокировка водителя, который выполняет заказ, запрещена")
    void blockIsRejectedWhileDelivering() {
        Delivery delivery = delivery(DeliveryStatus.ON_THE_WAY, DRIVER);
        when(deliveryRepository.findFirstByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(Optional.of(delivery));

        assertThatThrownBy(() -> deliveryService.releaseBeforeBlock(DRIVER)).isInstanceOf(DriverBusyException.class);
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ON_THE_WAY);
    }

    // ---------- действия администратора ----------

    @Test
    @DisplayName("Админ назначает курьера: доставка ASSIGNED, событие order.driver-assigned")
    void adminAssignsDriver() {
        Delivery delivery = delivery(DeliveryStatus.PENDING, null);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setStatus(DriverStatus.FREE);
        when(deliveryRepository.findByOrderId(delivery.getOrderId())).thenReturn(Optional.of(delivery));
        stubLock(delivery);
        when(driverRepository.findByIdForUpdate(DRIVER)).thenReturn(Optional.of(driver));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(false);

        deliveryService.assignByAdmin(delivery.getOrderId(), DRIVER);

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ASSIGNED);
        assertThat(delivery.getDriverId()).isEqualTo(DRIVER);
        verify(eventPublisher).publishAssigned(delivery);
    }

    @Test
    @DisplayName("Замена курьера: прежнему уходит order.driver-released, новому — назначение")
    void adminReplacesDriver() {
        UUID previous = UUID.randomUUID();
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED, previous);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setStatus(DriverStatus.AT_BRANCH);
        when(deliveryRepository.findByOrderId(delivery.getOrderId())).thenReturn(Optional.of(delivery));
        stubLock(delivery);
        when(driverRepository.findByIdForUpdate(DRIVER)).thenReturn(Optional.of(driver));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(false);

        deliveryService.assignByAdmin(delivery.getOrderId(), DRIVER);

        verify(eventPublisher).publishReleased(delivery.getOrderId(), previous);
        verify(eventPublisher).publishAssigned(delivery);
    }

    @Test
    @DisplayName("Назначение отклоняется: заказ уже принят, водитель заблокирован или занят")
    void adminAssignmentRules() {
        Delivery accepted = delivery(DeliveryStatus.PREPARING, UUID.randomUUID());
        when(deliveryRepository.findByOrderId(accepted.getOrderId())).thenReturn(Optional.of(accepted));
        stubLock(accepted);
        assertThatThrownBy(() -> deliveryService.assignByAdmin(accepted.getOrderId(), DRIVER)).isInstanceOf(ConflictException.class);

        Delivery pending = delivery(DeliveryStatus.PENDING, null);
        Driver blocked = new Driver();
        blocked.setId(DRIVER);
        blocked.setBlocked(true);
        blocked.setStatus(DriverStatus.FREE);
        when(deliveryRepository.findByOrderId(pending.getOrderId())).thenReturn(Optional.of(pending));
        stubLock(pending);
        when(driverRepository.findByIdForUpdate(DRIVER)).thenReturn(Optional.of(blocked));
        assertThatThrownBy(() -> deliveryService.assignByAdmin(pending.getOrderId(), DRIVER)).isInstanceOf(ConflictException.class);

        blocked.setBlocked(false);
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(true);
        assertThatThrownBy(() -> deliveryService.assignByAdmin(pending.getOrderId(), DRIVER)).isInstanceOf(DriverBusyException.class);
        verify(eventPublisher, never()).publishAssigned(any());
    }

    @Test
    @DisplayName("Закрытие заказа админом: доставка закрывается в любом статусе, водитель «в пути» становится свободным")
    void adminClosureFreesDriver() {
        Delivery delivery = delivery(DeliveryStatus.ON_THE_WAY, DRIVER);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setStatus(DriverStatus.ON_ROUTE);
        when(deliveryRepository.findByOrderIdForUpdate(delivery.getOrderId())).thenReturn(Optional.of(delivery));
        when(driverRepository.findById(DRIVER)).thenReturn(Optional.of(driver));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER), anyCollection())).thenReturn(false);

        deliveryService.closeByAdmin(delivery.getOrderId(), "CANCELLED");

        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.CANCELLED);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.FREE);
    }
}
