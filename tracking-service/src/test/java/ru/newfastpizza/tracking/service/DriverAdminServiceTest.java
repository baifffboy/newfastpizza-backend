package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.exception.DriverBusyException;
import ru.newfastpizza.tracking.mapper.DriverMapperImpl;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverAdminServiceTest {

    private static final UUID DRIVER_ID = UUID.randomUUID();

    @Mock
    private DriverRepository driverRepository;
    @Mock
    private DeliveryService deliveryService;
    @Mock
    private AuthClient authClient;
    @Mock
    private ru.newfastpizza.tracking.repository.DeliveryRepository deliveryRepository;
    @Mock
    private LocationService locationService;

    private DriverAdminService service;

    @BeforeEach
    void setUp() {
        service = new DriverAdminService(driverRepository, deliveryService, authClient, new DriverMapperImpl(), deliveryRepository,
                locationService);
    }

    private Driver driver() {
        Driver driver = new Driver();
        driver.setId(DRIVER_ID);
        driver.setStatus(DriverStatus.FREE);
        return driver;
    }

    @Test
    @DisplayName("Блокировка: сначала снимаем незавершённую доставку, затем блокируем учётку в auth-service, затем флаг у водителя")
    void blockFollowsTheRightOrder() {
        Driver driver = driver();
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));

        assertThat(service.block(DRIVER_ID).blocked()).isTrue();

        InOrder order = inOrder(deliveryService, authClient);
        order.verify(deliveryService).releaseBeforeBlock(DRIVER_ID);
        order.verify(authClient).block(DRIVER_ID);
        assertThat(driver.isBlocked()).isTrue();
    }

    @Test
    @DisplayName("Водитель выполняет заказ: блокировка отклонена, auth-service не вызывается, флаг не меняется")
    void blockOfBusyDriverIsRejected() {
        Driver driver = driver();
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));
        doThrow(new DriverBusyException("занят")).when(deliveryService).releaseBeforeBlock(DRIVER_ID);

        assertThatThrownBy(() -> service.block(DRIVER_ID)).isInstanceOf(DriverBusyException.class);

        verifyNoInteractions(authClient);
        assertThat(driver.isBlocked()).isFalse();
    }

    @Test
    @DisplayName("Разблокировка снимает блок и в auth-service, и у водителя")
    void unblockClearsFlag() {
        Driver driver = driver();
        driver.setBlocked(true);
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.of(driver));

        assertThat(service.unblock(DRIVER_ID).blocked()).isFalse();

        org.mockito.Mockito.verify(authClient).unblock(DRIVER_ID);
    }

    @Test
    @DisplayName("Неизвестный водитель → NotFoundException")
    void unknownDriver() {
        when(driverRepository.findById(DRIVER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.block(DRIVER_ID)).isInstanceOf(NotFoundException.class);
    }
}
