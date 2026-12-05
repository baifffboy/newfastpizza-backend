package ru.newfastpizza.tracking.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.tracking.dto.DriverLocation;
import ru.newfastpizza.tracking.dto.TrackingResponse;
import ru.newfastpizza.tracking.mapper.DeliveryMapper;
import ru.newfastpizza.tracking.model.Branch;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrackingQueryServiceTest {

    private static final UUID CUSTOMER = UUID.randomUUID();
    private static final UUID DRIVER = UUID.randomUUID();

    @Mock
    private DeliveryRepository deliveryRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private LocationService locationService;
    @Mock
    private BranchService branchService;

    private TrackingQueryService service;

    @BeforeEach
    void setUp() {
        service = new TrackingQueryService(deliveryRepository, driverRepository, locationService, branchService,
                new DeliveryMapper(new ObjectMapper()));
    }

    private Delivery delivery(DeliveryStatus status) {
        Delivery delivery = new Delivery();
        delivery.setId(UUID.randomUUID());
        delivery.setOrderId(UUID.randomUUID());
        delivery.setCustomerId(CUSTOMER);
        delivery.setDriverId(DRIVER);
        delivery.setStatus(status);
        delivery.setLatitude(56.34);
        delivery.setLongitude(44.02);
        delivery.setEtaMinutes(25);
        delivery.setRoutePolyline("[[56.3269,44.0059],[56.34,44.02]]");
        return delivery;
    }

    private Branch branch() {
        Branch branch = new Branch();
        branch.setLatitude(56.3269);
        branch.setLongitude(44.0059);
        return branch;
    }

    @Test
    @DisplayName("После принятия заказа водителем клиент видит имя курьера, его позицию и маршрут")
    void driverAndRouteAreVisibleAfterAcceptance() {
        Delivery delivery = delivery(DeliveryStatus.PREPARING);
        Driver driver = new Driver();
        driver.setId(DRIVER);
        driver.setFirstName("Пётр");
        driver.setStatus(DriverStatus.ON_ROUTE);
        when(deliveryRepository.findByOrderId(delivery.getOrderId())).thenReturn(Optional.of(delivery));
        when(branchService.get()).thenReturn(branch());
        when(driverRepository.findById(DRIVER)).thenReturn(Optional.of(driver));
        when(locationService.find(DRIVER)).thenReturn(Optional.of(new DriverLocation(56.33, 44.01, Instant.now())));

        TrackingResponse response = service.getForCustomer(CUSTOMER, delivery.getOrderId());

        assertThat(response.driver().firstName()).isEqualTo("Пётр");
        assertThat(response.driver().location().latitude()).isEqualTo(56.33);
        assertThat(response.route()).hasSize(2);
        assertThat(response.etaMinutes()).isEqualTo(25);
        assertThat(response.destination().longitude()).isEqualTo(44.02);
        assertThat(response.branch().latitude()).isEqualTo(56.3269);
    }

    @Test
    @DisplayName("Пока водитель не принял заказ, ни водитель, ни маршрут клиенту не показываются")
    void driverIsHiddenBeforeAcceptance() {
        Delivery delivery = delivery(DeliveryStatus.ASSIGNED);
        when(deliveryRepository.findByOrderId(delivery.getOrderId())).thenReturn(Optional.of(delivery));
        when(branchService.get()).thenReturn(branch());

        TrackingResponse response = service.getForCustomer(CUSTOMER, delivery.getOrderId());

        assertThat(response.driver()).isNull();
        assertThat(response.route()).isEmpty();
        assertThat(response.status()).isEqualTo(DeliveryStatus.ASSIGNED);
        verifyNoInteractions(driverRepository, locationService);
    }

    @Test
    @DisplayName("Доставка другого клиента → NotFoundException (позиция чужого курьера не раскрывается)")
    void foreignDeliveryIsNotFound() {
        Delivery delivery = delivery(DeliveryStatus.ON_THE_WAY);
        when(deliveryRepository.findByOrderId(delivery.getOrderId())).thenReturn(Optional.of(delivery));

        assertThatThrownBy(() -> service.getForCustomer(UUID.randomUUID(), delivery.getOrderId()))
                .isInstanceOf(NotFoundException.class);
    }
}
