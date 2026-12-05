package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.tracking.dto.DriverLocation;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DispatchServiceTest {

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private LocationService locationService;
    @Mock
    private BranchService branchService;
    @Mock
    private TrackingEventPublisher eventPublisher;

    @InjectMocks
    private DispatchService dispatchService;

    private Branch branch() {
        Branch branch = new Branch();
        branch.setLatitude(56.3269);
        branch.setLongitude(44.0059);
        return branch;
    }

    private Driver driver(DriverStatus status) {
        Driver driver = new Driver();
        driver.setId(UUID.randomUUID());
        driver.setStatus(status);
        return driver;
    }

    private Delivery delivery(DeliveryStatus status) {
        Delivery delivery = new Delivery();
        delivery.setId(UUID.randomUUID());
        delivery.setOrderId(UUID.randomUUID());
        delivery.setStatus(status);
        return delivery;
    }

    private DriverLocation at(double lat, double lon) {
        return new DriverLocation(lat, lon, Instant.now());
    }

    private void stubDeliveryAndBranch(Delivery delivery) {
        when(deliveryRepository.findByIdForUpdate(delivery.getId())).thenReturn(Optional.of(delivery));
        when(branchService.get()).thenReturn(branch());
    }

    @Test
    @DisplayName("Заказ достаётся ближайшему к филиалу свободному водителю")
    void assignsNearestFreeDriver() {
        Delivery delivery = delivery(DeliveryStatus.PENDING);
        Driver near = driver(DriverStatus.FREE);
        Driver far = driver(DriverStatus.FREE);
        stubDeliveryAndBranch(delivery);
        when(driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE)).thenReturn(List.of(far, near));
        when(locationService.find(near.getId())).thenReturn(Optional.of(at(56.3275, 44.0065)));
        when(locationService.find(far.getId())).thenReturn(Optional.of(at(56.40, 44.20)));
        when(driverRepository.findByIdForUpdate(near.getId())).thenReturn(Optional.of(near));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(near.getId()), anyCollection())).thenReturn(false);

        boolean assigned = dispatchService.tryAssign(delivery.getId());

        assertThat(assigned).isTrue();
        assertThat(delivery.getDriverId()).isEqualTo(near.getId());
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ASSIGNED);
        assertThat(delivery.getAssignedAt()).isNotNull();
        verify(eventPublisher).publishAssigned(delivery);
    }

    @Test
    @DisplayName("Водитель, уже отказавшийся от этой доставки, пропускается")
    void skipsDriversWhoRejectedThisDelivery() {
        Delivery delivery = delivery(DeliveryStatus.PENDING);
        Driver rejected = driver(DriverStatus.FREE);
        Driver other = driver(DriverStatus.FREE);
        delivery.getRejectedDriverIds().add(rejected.getId());
        stubDeliveryAndBranch(delivery);
        when(driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE)).thenReturn(List.of(rejected, other));
        when(locationService.find(other.getId())).thenReturn(Optional.of(at(56.40, 44.20)));
        when(driverRepository.findByIdForUpdate(other.getId())).thenReturn(Optional.of(other));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(other.getId()), anyCollection())).thenReturn(false);

        assertThat(dispatchService.tryAssign(delivery.getId())).isTrue();
        assertThat(delivery.getDriverId()).isEqualTo(other.getId());
    }

    @Test
    @DisplayName("Водитель без свежей позиции (офлайн) заказ не получает")
    void offlineDriversAreIgnored() {
        Delivery delivery = delivery(DeliveryStatus.PENDING);
        Driver offline = driver(DriverStatus.FREE);
        stubDeliveryAndBranch(delivery);
        when(driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE)).thenReturn(List.of(offline));
        when(locationService.find(offline.getId())).thenReturn(Optional.empty());

        assertThat(dispatchService.tryAssign(delivery.getId())).isFalse();
        assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.PENDING);
        verify(driverRepository, never()).findByIdForUpdate(any());
        verify(eventPublisher, never()).publishAssigned(any());
    }

    @Test
    @DisplayName("Водитель с активной доставкой пропускается")
    void busyDriverIsSkipped() {
        Delivery delivery = delivery(DeliveryStatus.PENDING);
        Driver busy = driver(DriverStatus.FREE);
        stubDeliveryAndBranch(delivery);
        when(driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE)).thenReturn(List.of(busy));
        when(locationService.find(busy.getId())).thenReturn(Optional.of(at(56.33, 44.01)));
        when(driverRepository.findByIdForUpdate(busy.getId())).thenReturn(Optional.of(busy));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(busy.getId()), anyCollection())).thenReturn(true);

        assertThat(dispatchService.tryAssign(delivery.getId())).isFalse();
        verify(eventPublisher, never()).publishAssigned(any());
    }

    @Test
    @DisplayName("Статус водителя изменился между выбором и блокировкой строки — заказ ему не назначается")
    void driverWhoChangedStatusMeanwhileIsSkipped() {
        Delivery delivery = delivery(DeliveryStatus.PENDING);
        Driver stale = driver(DriverStatus.FREE);
        Driver locked = new Driver();
        locked.setId(stale.getId());
        locked.setStatus(DriverStatus.AT_BRANCH);
        stubDeliveryAndBranch(delivery);
        when(driverRepository.findByStatusAndBlockedFalse(DriverStatus.FREE)).thenReturn(List.of(stale));
        when(locationService.find(stale.getId())).thenReturn(Optional.of(at(56.33, 44.01)));
        when(driverRepository.findByIdForUpdate(stale.getId())).thenReturn(Optional.of(locked));

        assertThat(dispatchService.tryAssign(delivery.getId())).isFalse();
    }

    @Test
    @DisplayName("Доставка уже не в очереди (назначена/отменена) — ничего не делаем")
    void nonPendingDeliveryIsLeftAlone() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED);
        when(deliveryRepository.findByIdForUpdate(delivery.getId())).thenReturn(Optional.of(delivery));

        assertThat(dispatchService.tryAssign(delivery.getId())).isFalse();
        verifyNoInteractions(driverRepository, locationService, eventPublisher);
    }

    @Test
    @DisplayName("Несуществующая доставка → false")
    void missingDeliveryReturnsFalse() {
        UUID id = UUID.randomUUID();
        when(deliveryRepository.findByIdForUpdate(id)).thenReturn(Optional.empty());

        assertThat(dispatchService.tryAssign(id)).isFalse();
    }

    @Test
    @DisplayName("Список ожидающих доставок содержит только id")
    void pendingIdsAreListed() {
        Delivery first = delivery(DeliveryStatus.PENDING);
        Delivery second = delivery(DeliveryStatus.PENDING);
        when(deliveryRepository.findByStatusOrderByCreatedAtAsc(DeliveryStatus.PENDING)).thenReturn(List.of(first, second));

        assertThat(dispatchService.pendingDeliveryIds()).containsExactly(first.getId(), second.getId());
    }
}
