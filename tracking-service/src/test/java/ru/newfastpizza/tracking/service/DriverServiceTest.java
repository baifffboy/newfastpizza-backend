package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.dto.LocationPingRequest;
import ru.newfastpizza.tracking.exception.DriverBlockedException;
import ru.newfastpizza.tracking.exception.DriverBusyException;
import ru.newfastpizza.tracking.mapper.DeliveryMapper;
import ru.newfastpizza.tracking.mapper.DriverMapperImpl;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverServiceTest {

    private static final UUID DRIVER_ID = UUID.randomUUID();

    @Mock
    private DriverRepository driverRepository;
    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private LocationService locationService;

    private DriverService driverService;

    @BeforeEach
    void setUp() {
        driverService = new DriverService(driverRepository, deliveryRepository, locationService,
                new DriverMapperImpl(), new DeliveryMapper(new ObjectMapper()));
    }

    private Driver driver(DriverStatus status, boolean blocked) {
        Driver driver = new Driver();
        driver.setId(DRIVER_ID);
        driver.setLogin("driver1");
        driver.setFirstName("Пётр");
        driver.setLastName("Сидоров");
        driver.setStatus(status);
        driver.setBlocked(blocked);
        return driver;
    }

    @Test
    @DisplayName("Заблокированный водитель не может ничего делать → DriverBlockedException")
    void blockedDriverIsRejected() {
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver(DriverStatus.FREE, true)));

        assertThatThrownBy(() -> driverService.me(DRIVER_ID)).isInstanceOf(DriverBlockedException.class);
    }

    @Test
    @DisplayName("Пинг сохраняет позицию и применяет переданный статус")
    void pingStoresLocationAndStatus() {
        Driver driver = driver(DriverStatus.AT_BRANCH, false);
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER_ID), eq(DeliveryStatus.ACTIVE))).thenReturn(false);

        driverService.ping(DRIVER_ID, new LocationPingRequest(56.3, 44.0, DriverStatus.FREE));

        verify(locationService).save(DRIVER_ID, 56.3, 44.0);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.FREE);
    }

    @Test
    @DisplayName("Пинг без статуса только обновляет позицию")
    void pingWithoutStatusOnlyUpdatesLocation() {
        Driver driver = driver(DriverStatus.FREE, false);
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));

        driverService.ping(DRIVER_ID, new LocationPingRequest(56.3, 44.0, null));

        verify(locationService).save(DRIVER_ID, 56.3, 44.0);
        verifyNoInteractions(deliveryRepository);
        assertThat(driver.getStatus()).isEqualTo(DriverStatus.FREE);
    }

    @Test
    @DisplayName("Пока есть активная доставка, статус «свободен»/«в филиале» выставить нельзя")
    void cannotBecomeFreeWhileDelivering() {
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver(DriverStatus.ON_ROUTE, false)));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER_ID), eq(DeliveryStatus.ACTIVE))).thenReturn(true);

        assertThatThrownBy(() -> driverService.changeStatus(DRIVER_ID, DriverStatus.FREE)).isInstanceOf(DriverBusyException.class);
    }

    @Test
    @DisplayName("Статус «в пути» при активной доставке допустим")
    void onRouteIsAllowedWhileDelivering() {
        Driver driver = driver(DriverStatus.FREE, false);
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));
        when(deliveryRepository.existsByDriverIdAndStatusIn(eq(DRIVER_ID), eq(DeliveryStatus.ACTIVE))).thenReturn(true);

        assertThat(driverService.changeStatus(DRIVER_ID, DriverStatus.ON_ROUTE).status()).isEqualTo(DriverStatus.ON_ROUTE);
    }

    @Test
    @DisplayName("Текущая доставка: пусто, если заказов нет; иначе данные для водителя")
    void currentDelivery() {
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver(DriverStatus.FREE, false)));
        Delivery delivery = new Delivery();
        delivery.setId(UUID.randomUUID());
        delivery.setOrderId(UUID.randomUUID());
        delivery.setStatus(DeliveryStatus.ASSIGNED);
        delivery.setCustomerPhone("+79990000000");
        delivery.setTotalAmount(new BigDecimal("1747.00"));
        when(deliveryRepository.findFirstByDriverIdAndStatusIn(eq(DRIVER_ID), eq(DeliveryStatus.ACTIVE)))
                .thenReturn(Optional.empty(), Optional.of(delivery));

        assertThat(driverService.currentDelivery(DRIVER_ID)).isEmpty();
        Optional<DeliveryResponse> current = driverService.currentDelivery(DRIVER_ID);

        assertThat(current).isPresent();
        assertThat(current.get().status()).isEqualTo(DeliveryStatus.ASSIGNED);
        assertThat(current.get().customerPhone()).isEqualTo("+79990000000");
    }
}
