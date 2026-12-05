package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.tracking.dto.DriverLocation;
import ru.newfastpizza.tracking.dto.GeoPoint;
import ru.newfastpizza.tracking.dto.TrackingDriverInfo;
import ru.newfastpizza.tracking.dto.TrackingResponse;
import ru.newfastpizza.tracking.mapper.DeliveryMapper;
import ru.newfastpizza.tracking.model.Branch;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;
import ru.newfastpizza.tracking.repository.DeliveryRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.List;
import java.util.UUID;

/** Данные отслеживания для клиента: позиция курьера и маршрут. */
@Service
@RequiredArgsConstructor
public class TrackingQueryService {

    private final DeliveryRepository deliveryRepository;
    private final DriverRepository driverRepository;
    private final LocationService locationService;
    private final BranchService branchService;
    private final DeliveryMapper deliveryMapper;

    /**
     * Показывает водителя и маршрут только после принятия заказа водителем.
     *
     * @param customerId клиент
     * @param orderId    заказ клиента
     * @return состояние доставки
     */
    @Transactional(readOnly = true)
    public TrackingResponse getForCustomer(UUID customerId, UUID orderId) {
        Delivery delivery = deliveryRepository.findByOrderId(orderId)
                .filter(d -> customerId.equals(d.getCustomerId()))
                .orElseThrow(() -> new NotFoundException("Информация о доставке не найдена"));
        Branch branch = branchService.get();

        boolean visible = delivery.getStatus() == DeliveryStatus.PREPARING || delivery.getStatus() == DeliveryStatus.ON_THE_WAY;
        TrackingDriverInfo driverInfo = null;
        List<GeoPoint> route = List.of();
        if (visible && delivery.getDriverId() != null) {
            route = deliveryMapper.readRoute(delivery);
            driverInfo = driverRepository.findById(delivery.getDriverId()).map(driver -> {
                DriverLocation location = locationService.find(driver.getId()).orElse(null);
                return new TrackingDriverInfo(driver.getFirstName(), driver.getStatus(),
                        location == null ? null : new GeoPoint(location.latitude(), location.longitude()),
                        location == null ? null : location.updatedAt());
            }).orElse(null);
        }
        return new TrackingResponse(orderId, delivery.getStatus(), delivery.getEtaMinutes(),
                new GeoPoint(branch.getLatitude(), branch.getLongitude()),
                new GeoPoint(delivery.getLatitude(), delivery.getLongitude()),
                driverInfo, route);
    }
}
