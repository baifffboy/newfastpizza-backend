package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.contract.DeliveryStage;
import ru.newfastpizza.common.contract.DeliveryStageRequest;
import ru.newfastpizza.common.event.OrderConfirmedEvent;
import ru.newfastpizza.common.exception.ConflictException;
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

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Жизненный цикл доставки: создание по событию заказа, действия водителя (принять / отказаться /
 * забрал / доставил), освобождение по таймауту. Статус заказа в cart-service меняется синхронно (Feign),
 * чтобы конфликт с отменой клиентом обнаруживался сразу.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DriverRepository driverRepository;
    private final BranchService branchService;
    private final RoutingService routingService;
    private final DeliveryEstimateService estimateService;
    private final OrderClient orderClient;
    private final TrackingEventPublisher eventPublisher;
    private final DeliveryMapper deliveryMapper;
    private final DeliveryProperties properties;
    private final JdbcTemplate jdbc;

    /**
     * Создаёт доставку по событию «заказ подтверждён». Идемпотентно по orderId.
     *
     * @param event событие
     * @return идентификатор новой доставки или пусто, если она уже существует либо заказ закрыт
     */
    @Transactional
    public Optional<UUID> createFromEvent(OrderConfirmedEvent event) {
        if (recordOrderEvent(event.orderId(), false) || deliveryRepository.findByOrderId(event.orderId()).isPresent()) {
            return Optional.empty();
        }
        Branch branch = branchService.get();
        RouteInfo route = routingService.buildRoute(branch.getLatitude(), branch.getLongitude(), event.latitude(), event.longitude());

        Delivery delivery = new Delivery();
        delivery.setOrderId(event.orderId());
        delivery.setCustomerId(event.customerId());
        delivery.setCustomerPhone(event.customerPhone());
        delivery.setAddressText(event.addressText());
        delivery.setLatitude(event.latitude());
        delivery.setLongitude(event.longitude());
        delivery.setTotalAmount(event.totalAmount());
        delivery.setDistanceMeters(route.distanceMeters());
        delivery.setEtaMinutes(estimateService.etaMinutes(route));
        delivery.setRoutePolyline(deliveryMapper.writePolyline(route.polyline()));
        delivery.setStatus(DeliveryStatus.PENDING);
        return Optional.of(deliveryRepository.save(delivery).getId());
    }

    /**
     * Отмена по событию клиента — только пока водитель не принял заказ.
     *
     * @param orderId заказ
     */
    @Transactional
    public void cancelFromEvent(UUID orderId) {
        recordOrderEvent(orderId, true);
        deliveryRepository.findByOrderIdForUpdate(orderId).ifPresent(delivery -> {
            if (delivery.getStatus() == DeliveryStatus.PENDING || delivery.getStatus() == DeliveryStatus.ASSIGNED) {
                delivery.setStatus(DeliveryStatus.CANCELLED);
                log.info("Доставка заказа {} отменена клиентом", orderId);
            }
        });
    }

    /**
     * Ручное назначение (или замена) курьера администратором — пока водитель не принял заказ.
     * Новому водителю нужно подтвердить заказ за {@code assignment-timeout}, иначе заказ вернётся в очередь.
     *
     * @param orderId  заказ
     * @param driverId выбранный водитель
     * @return доставка
     */
    @Transactional
    public DeliveryResponse assignByAdmin(UUID orderId, UUID driverId) {
        UUID deliveryId = deliveryRepository.findByOrderId(orderId)
                .orElseThrow(() -> new NotFoundException("Доставка заказа не найдена (заказ ещё обрабатывается или не существует)"))
                .getId();
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new NotFoundException("Доставка заказа не найдена"));
        if (delivery.getStatus() != DeliveryStatus.PENDING && delivery.getStatus() != DeliveryStatus.ASSIGNED) {
            throw new ConflictException("Курьера можно назначить, пока заказ не принят водителем");
        }
        Driver driver = driverRepository.findByIdForUpdate(driverId)
                .orElseThrow(() -> new NotFoundException("Водитель не найден"));
        if (driver.isBlocked()) {
            throw new ConflictException("Водитель заблокирован");
        }
        if (driver.getStatus() == DriverStatus.ON_ROUTE) {
            throw new DriverBusyException("Водитель в пути и не может принять заказ");
        }
        UUID previous = delivery.getDriverId();
        boolean sameDriver = driverId.equals(previous);
        if (!sameDriver && deliveryRepository.existsByDriverIdAndStatusIn(driverId, DeliveryStatus.ACTIVE)) {
            throw new DriverBusyException("У водителя уже есть активный заказ");
        }
        if (previous != null && !sameDriver) {
            eventPublisher.publishReleased(orderId, previous);
        }
        delivery.setDriverId(driverId);
        delivery.setStatus(DeliveryStatus.ASSIGNED);
        delivery.setAssignedAt(Instant.now());
        eventPublisher.publishAssigned(delivery);
        log.info("Администратор назначил водителя {} на заказ {}", driverId, orderId);
        return deliveryMapper.toResponse(delivery);
    }

    /**
     * Администратор вручную закрыл заказ в cart-service (отмена или «доставлен»): закрываем доставку
     * в любом незавершённом статусе и освобождаем водителя.
     *
     * @param orderId заказ
     * @param status  итоговый статус: {@code CANCELLED} или {@code DELIVERED}
     */
    @Transactional
    public void closeByAdmin(UUID orderId, String status) {
        recordOrderEvent(orderId, true);
        deliveryRepository.findByOrderIdForUpdate(orderId).ifPresent(delivery -> {
            if (delivery.getStatus() == DeliveryStatus.DELIVERED || delivery.getStatus() == DeliveryStatus.CANCELLED) {
                return;
            }
            UUID driverId = delivery.getDriverId();
            delivery.setStatus("DELIVERED".equals(status) ? DeliveryStatus.DELIVERED : DeliveryStatus.CANCELLED);
            if (driverId != null) {
                driverRepository.findById(driverId).ifPresent(driver -> {
                    if (driver.getStatus() == DriverStatus.ON_ROUTE
                            && !deliveryRepository.existsByDriverIdAndStatusIn(driverId, DeliveryStatus.ACTIVE)) {
                        driver.setStatus(DriverStatus.FREE);
                    }
                });
            }
            log.info("Заказ {} закрыт администратором: {}", orderId, status);
        });
    }

    /**
     * Водитель принимает назначенный заказ. Если клиент уже отменил заказ, cart-service отвечает 409 —
     * доставка закрывается (откат не выполняется благодаря {@code noRollbackFor}), водитель получает отказ.
     *
     * @param driverId   водитель
     * @param deliveryId доставка
     * @return доставка
     */
    @Transactional(noRollbackFor = ConflictException.class)
    public DeliveryResponse accept(UUID driverId, UUID deliveryId) {
        Delivery delivery = findOwnedForUpdate(driverId, deliveryId);
        requireStatus(delivery, DeliveryStatus.ASSIGNED, "Доставка не ожидает подтверждения");
        try {
            orderClient.updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.PREPARING, driverId));
        } catch (ConflictException e) {
            delivery.setStatus(DeliveryStatus.CANCELLED);
            throw new ConflictException("Заказ уже отменён клиентом или недоступен");
        }
        delivery.setStatus(DeliveryStatus.PREPARING);
        return deliveryMapper.toResponse(delivery);
    }

    /**
     * Водитель отказывается от назначенного заказа: заказ возвращается в очередь, водителю не назначается повторно.
     *
     * @param driverId   водитель
     * @param deliveryId доставка
     */
    @Transactional
    public void decline(UUID driverId, UUID deliveryId) {
        Delivery delivery = findOwnedForUpdate(driverId, deliveryId);
        requireStatus(delivery, DeliveryStatus.ASSIGNED, "Отказаться можно только от ещё не принятого заказа");
        release(delivery);
    }

    /**
     * Водитель забрал заказ в филиале и выезжает к клиенту.
     *
     * @param driverId   водитель
     * @param deliveryId доставка
     * @return доставка
     */
    @Transactional
    public DeliveryResponse pickup(UUID driverId, UUID deliveryId) {
        Delivery delivery = findOwnedForUpdate(driverId, deliveryId);
        requireStatus(delivery, DeliveryStatus.PREPARING, "Заказ нужно сначала принять");
        orderClient.updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.ON_THE_WAY, driverId));
        delivery.setStatus(DeliveryStatus.ON_THE_WAY);
        driverRepository.findById(driverId).ifPresent(driver -> driver.setStatus(DriverStatus.ON_ROUTE));
        return deliveryMapper.toResponse(delivery);
    }

    /**
     * Заказ вручён клиенту.
     *
     * @param driverId   водитель
     * @param deliveryId доставка
     * @return доставка
     */
    @Transactional
    public DeliveryResponse complete(UUID driverId, UUID deliveryId) {
        Delivery delivery = findOwnedForUpdate(driverId, deliveryId);
        requireStatus(delivery, DeliveryStatus.ON_THE_WAY, "Заказ ещё не в пути");
        orderClient.updateStage(delivery.getOrderId(), new DeliveryStageRequest(DeliveryStage.DELIVERED, driverId));
        delivery.setStatus(DeliveryStatus.DELIVERED);
        driverRepository.findById(driverId).ifPresent(driver -> driver.setStatus(DriverStatus.FREE));
        return deliveryMapper.toResponse(delivery);
    }

    /**
     * Снимает водителей, не подтвердивших заказ за {@code app.delivery.assignment-timeout}.
     *
     * @return сколько доставок возвращено в очередь
     */
    @Transactional
    public int releaseTimedOut() {
        Instant threshold = Instant.now().minus(properties.assignmentTimeout());
        List<Delivery> expired = deliveryRepository.findByStatusAndAssignedAtBefore(DeliveryStatus.ASSIGNED, threshold);
        expired.forEach(delivery -> {
            log.info("Водитель {} не подтвердил заказ {} вовремя", delivery.getDriverId(), delivery.getOrderId());
            release(delivery);
        });
        return expired.size();
    }

    /**
     * Подготовка к блокировке водителя: ещё не принятая доставка возвращается в очередь,
     * принятая или в пути — блокировка запрещена.
     *
     * @param driverId водитель
     */
    @Transactional
    public void releaseBeforeBlock(UUID driverId) {
        deliveryRepository.findFirstByDriverIdAndStatusIn(driverId, DeliveryStatus.ACTIVE).ifPresent(delivery -> {
            if (delivery.getStatus() == DeliveryStatus.ASSIGNED) {
                release(delivery);
            } else {
                throw new DriverBusyException("Водитель выполняет заказ — заблокировать можно после завершения доставки");
            }
        });
    }

    // События заказа приходят из разных топиков. Запись сериализует их обработку
    // и сохраняет закрытие, даже если подтверждение ещё не пришло.
    private boolean recordOrderEvent(UUID orderId, boolean closed) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                INSERT INTO delivery_order_state (order_id, closed)
                VALUES (?, ?)
                ON CONFLICT (order_id) DO UPDATE
                SET closed = delivery_order_state.closed OR EXCLUDED.closed
                RETURNING closed
                """, Boolean.class, orderId, closed));
    }

    private void release(Delivery delivery) {
        UUID driverId = delivery.getDriverId();
        if (driverId != null) {
            delivery.getRejectedDriverIds().add(driverId);
        }
        delivery.setDriverId(null);
        delivery.setAssignedAt(null);
        delivery.setStatus(DeliveryStatus.PENDING);
        if (driverId != null) {
            eventPublisher.publishReleased(delivery.getOrderId(), driverId);
        }
    }

    private Delivery findOwnedForUpdate(UUID driverId, UUID deliveryId) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId)
                .orElseThrow(() -> new NotFoundException("Доставка не найдена"));
        if (!driverId.equals(delivery.getDriverId())) {
            throw new NotFoundException("Доставка не найдена");
        }
        return delivery;
    }

    private void requireStatus(Delivery delivery, DeliveryStatus expected, String message) {
        if (delivery.getStatus() != expected) {
            throw new ConflictException(message);
        }
    }
}
