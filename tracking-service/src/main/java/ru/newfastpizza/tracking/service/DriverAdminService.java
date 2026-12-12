package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.web.PageResponse;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.dto.AdminDeliveryResponse;
import ru.newfastpizza.tracking.dto.AdminDriverResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.mapper.DriverMapper;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Управление водителями со стороны администратора. */
@Service
@RequiredArgsConstructor
public class DriverAdminService {

    private final DriverRepository driverRepository;
    private final DeliveryService deliveryService;
    private final AuthClient authClient;
    private final DriverMapper driverMapper;
    private final DeliveryRepository deliveryRepository;
    private final LocationService locationService;

    /**
     * @param pageable страница
     * @return все водители с числом доставленных заказов
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminDriverResponse> list(Pageable pageable) {
        Page<Driver> page = driverRepository.findAll(pageable);
        Map<UUID, Long> delivered = new HashMap<>();
        if (!page.isEmpty()) {
            deliveryRepository.countByDriverIds(page.getContent().stream().map(Driver::getId).toList(), DeliveryStatus.DELIVERED)
                    .forEach(row -> delivered.put((UUID) row[0], (Long) row[1]));
        }
        return PageResponse.of(page, driver -> driverMapper.toAdminResponse(driver, delivered.getOrDefault(driver.getId(), 0L),
                locationService.find(driver.getId()).isPresent()));
    }

    /**
     * История доставок водителя (назначенные на него заказы, новые сверху).
     *
     * @param driverId водитель
     * @param pageable страница
     * @return доставки водителя
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminDeliveryResponse> deliveries(UUID driverId, Pageable pageable) {
        find(driverId);
        return PageResponse.of(deliveryRepository.findByDriverId(driverId, pageable), this::toAdminDelivery);
    }

    /**
     * Блокирует водителя: он не получает заказы и не может войти.
     *
     * @param driverId водитель
     * @return водитель
     */
    @Transactional
    public DriverResponse block(UUID driverId) {
        Driver driver = find(driverId);
        deliveryService.releaseBeforeBlock(driverId);
        authClient.block(driverId);
        driver.setBlocked(true);
        return driverMapper.toResponse(driver);
    }

    /**
     * @param driverId водитель
     * @return водитель
     */
    @Transactional
    public DriverResponse unblock(UUID driverId) {
        Driver driver = find(driverId);
        authClient.unblock(driverId);
        driver.setBlocked(false);
        return driverMapper.toResponse(driver);
    }

    private AdminDeliveryResponse toAdminDelivery(Delivery d) {
        return new AdminDeliveryResponse(d.getId(), d.getOrderId(), d.getStatus(), d.getAddressText(), d.getCustomerPhone(),
                d.getTotalAmount(), d.getDistanceMeters(), d.getEtaMinutes(), d.getCreatedAt(), d.getUpdatedAt());
    }

    private Driver find(UUID driverId) {
        return driverRepository.findById(driverId).orElseThrow(() -> new NotFoundException("Водитель не найден"));
    }
}
