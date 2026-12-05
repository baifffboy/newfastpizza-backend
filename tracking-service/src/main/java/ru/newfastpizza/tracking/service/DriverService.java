package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.dto.LocationPingRequest;
import ru.newfastpizza.tracking.exception.DriverBlockedException;
import ru.newfastpizza.tracking.exception.DriverBusyException;
import ru.newfastpizza.tracking.mapper.DeliveryMapper;
import ru.newfastpizza.tracking.mapper.DriverMapper;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.Optional;
import java.util.UUID;

/** Операции водителя: профиль, позиция, статус, текущая доставка. */
@Service
@RequiredArgsConstructor
public class DriverService {

    private final DriverRepository driverRepository;
    private final DeliveryRepository deliveryRepository;
    private final LocationService locationService;
    private final DriverMapper driverMapper;
    private final DeliveryMapper deliveryMapper;

    /**
     * Возвращает водителя и проверяет, что он не заблокирован.
     *
     * @param driverId идентификатор водителя
     * @return водитель
     */
    @Transactional(readOnly = true)
    public Driver getActiveDriver(UUID driverId) {
        Driver driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new NotFoundException("Профиль водителя не найден"));
        if (driver.isBlocked()) {
            throw new DriverBlockedException();
        }
        return driver;
    }

    /**
     * @param driverId водитель
     * @return профиль
     */
    @Transactional(readOnly = true)
    public DriverResponse me(UUID driverId) {
        return driverMapper.toResponse(getActiveDriver(driverId));
    }

    /**
     * Приём позиции (раз в ~10 секунд) и опционально статуса.
     *
     * @param driverId водитель
     * @param ping     позиция и статус
     */
    @Transactional
    public void ping(UUID driverId, LocationPingRequest ping) {
        Driver driver = getActiveDriver(driverId);
        locationService.save(driverId, ping.latitude(), ping.longitude());
        if (ping.status() != null && ping.status() != driver.getStatus()) {
            applyStatus(driver, ping.status());
        }
    }

    /**
     * @param driverId водитель
     * @param status   новый статус
     * @return профиль после смены
     */
    @Transactional
    public DriverResponse changeStatus(UUID driverId, DriverStatus status) {
        Driver driver = getActiveDriver(driverId);
        applyStatus(driver, status);
        return driverMapper.toResponse(driver);
    }

    /**
     * @param driverId водитель
     * @return текущая доставка (назначенная, принятая или в пути), если есть
     */
    @Transactional(readOnly = true)
    public Optional<DeliveryResponse> currentDelivery(UUID driverId) {
        getActiveDriver(driverId);
        return deliveryRepository.findFirstByDriverIdAndStatusIn(driverId, DeliveryStatus.ACTIVE)
                .map(deliveryMapper::toResponse);
    }

    private void applyStatus(Driver driver, DriverStatus status) {
        boolean busy = deliveryRepository.existsByDriverIdAndStatusIn(driver.getId(), DeliveryStatus.ACTIVE);
        if (busy && status != DriverStatus.ON_ROUTE) {
            throw new DriverBusyException("Нельзя сменить статус на «" + status.getLabel() + "» до завершения текущей доставки");
        }
        driver.setStatus(status);
    }
}
