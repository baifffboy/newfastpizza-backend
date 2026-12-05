package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.web.PageResponse;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.mapper.DriverMapper;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.UUID;

/** Управление водителями со стороны администратора. */
@Service
@RequiredArgsConstructor
public class DriverAdminService {

    private final DriverRepository driverRepository;
    private final DeliveryService deliveryService;
    private final AuthClient authClient;
    private final DriverMapper driverMapper;

    /**
     * @param pageable страница
     * @return все водители
     */
    @Transactional(readOnly = true)
    public PageResponse<DriverResponse> list(Pageable pageable) {
        return PageResponse.of(driverRepository.findAll(pageable), driverMapper::toResponse);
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

    private Driver find(UUID driverId) {
        return driverRepository.findById(driverId).orElseThrow(() -> new NotFoundException("Водитель не найден"));
    }
}
