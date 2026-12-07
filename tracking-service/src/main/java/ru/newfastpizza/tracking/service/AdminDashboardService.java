package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.newfastpizza.tracking.client.OrderClient;
import ru.newfastpizza.tracking.dto.DashboardResponse;
import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DriverApplicationRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

/** Сводка для обзорной страницы администратора: заказы (из cart-service), водители и заявки. */
@Service
@RequiredArgsConstructor
public class AdminDashboardService {

    private final DriverRepository driverRepository;
    private final DriverApplicationRepository applicationRepository;
    private final OrderClient orderClient;

    /** @return сводка */
    public DashboardResponse get() {
        DashboardResponse.DriverStats drivers = new DashboardResponse.DriverStats(
                driverRepository.count(),
                driverRepository.countByBlockedTrue(),
                driverRepository.countByStatusAndBlockedFalse(DriverStatus.FREE),
                driverRepository.countByStatusAndBlockedFalse(DriverStatus.ON_ROUTE),
                driverRepository.countByStatusAndBlockedFalse(DriverStatus.AT_BRANCH));
        return new DashboardResponse(orderClient.stats(), drivers, applicationRepository.countByStatus(ApplicationStatus.PENDING));
    }
}
