package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.tracking.dto.DriverLocation;
import ru.newfastpizza.tracking.model.Branch;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Автоматическое назначение заказа свободному водителю.
 * Кандидаты: статус FREE, не заблокирован, нет активной доставки, не отказывался от этой доставки
 * и недавно присылал позицию (не офлайн). Выбирается ближайший к филиалу.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchService {

    private final DeliveryRepository deliveryRepository;
    private final DriverRepository driverRepository;
    private final LocationService locationService;
    private final BranchService branchService;
    private final TrackingEventPublisher eventPublisher;

    private record Candidate(Driver driver, DriverLocation location) {
    }

    /** @return идентификаторы доставок, ожидающих водителя (старые первыми) */
    @Transactional(readOnly = true)
    public List<UUID> pendingDeliveryIds() {
        return deliveryRepository.findByStatusOrderByCreatedAtAsc(DeliveryStatus.PENDING).stream()
                .map(Delivery::getId)
                .toList();
    }

    /**
     * Пытается назначить водителя. Строки доставки и выбранного водителя блокируются
     * ({@code SELECT ... FOR UPDATE}), поэтому два диспетчера не назначат одного водителя дважды.
     *
     * @param deliveryId доставка
     * @return {@code true}, если водитель назначен
     */
    @Transactional
    public boolean tryAssign(UUID deliveryId) {
        Delivery delivery = deliveryRepository.findByIdForUpdate(deliveryId).orElse(null);
        if (delivery == null || delivery.getStatus() != DeliveryStatus.PENDING) {
            return false;
        }
        Branch branch = branchService.get();
        List<Candidate> candidates = driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE).stream()
                .filter(d -> !delivery.getRejectedDriverIds().contains(d.getId()))
                .map(d -> new Candidate(d, locationService.find(d.getId()).orElse(null)))
                .filter(c -> c.location() != null)
                .sorted(Comparator.comparingDouble(c -> GeoUtils.distanceMeters(
                        branch.getLatitude(), branch.getLongitude(), c.location().latitude(), c.location().longitude())))
                .toList();

        for (Candidate candidate : candidates) {
            Driver driver = driverRepository.findByIdForUpdate(candidate.driver().getId()).orElse(null);
            if (driver == null || driver.isBlocked() || driver.getStatus() != DriverStatus.FREE) {
                continue;
            }
            if (deliveryRepository.existsByDriverIdAndStatusIn(driver.getId(), DeliveryStatus.ACTIVE)) {
                continue;
            }
            delivery.setDriverId(driver.getId());
            delivery.setStatus(DeliveryStatus.ASSIGNED);
            delivery.setAssignedAt(Instant.now());
            eventPublisher.publishAssigned(delivery);
            log.info("Заказ {} назначен водителю {}", delivery.getOrderId(), driver.getId());
            return true;
        }
        return false;
    }
}
