package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.newfastpizza.common.contract.DeliveryEstimateRequest;
import ru.newfastpizza.common.contract.DeliveryEstimateResponse;
import ru.newfastpizza.tracking.config.DeliveryProperties;
import ru.newfastpizza.tracking.dto.ResolvedPoint;
import ru.newfastpizza.tracking.dto.RouteInfo;
import ru.newfastpizza.tracking.model.Branch;

/** Расчёт расстояния и ориентировочного времени доставки от филиала. */
@Service
@RequiredArgsConstructor
public class DeliveryEstimateService {

    private final GeocodingService geocodingService;
    private final RoutingService routingService;
    private final BranchService branchService;
    private final DeliveryProperties properties;

    /**
     * @param request адрес или координаты
     * @return расчёт
     */
    public DeliveryEstimateResponse estimate(DeliveryEstimateRequest request) {
        ResolvedPoint point = geocodingService.resolve(request.address(), request.latitude(), request.longitude());
        Branch branch = branchService.get();
        RouteInfo route = routingService.buildRoute(branch.getLatitude(), branch.getLongitude(), point.latitude(), point.longitude());
        return new DeliveryEstimateResponse(point.latitude(), point.longitude(), point.address(),
                route.distanceMeters(), etaMinutes(route));
    }

    /**
     * @param route маршрут
     * @return время приготовления плюс время в пути, минут
     */
    public int etaMinutes(RouteInfo route) {
        return properties.preparationMinutes() + (int) Math.ceil(route.durationSeconds() / 60.0);
    }
}
