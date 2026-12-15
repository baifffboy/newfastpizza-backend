package ru.newfastpizza.tracking.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.newfastpizza.tracking.dto.AdminDriverResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.model.Driver;

/** Преобразования водителя. */
@Mapper
public interface DriverMapper {

    @Mapping(target = "statusLabel", expression = "java(driver.getStatus().getLabel())")
    DriverResponse toResponse(Driver driver);

    default AdminDriverResponse toAdminResponse(Driver driver, long completedDeliveries, boolean online) {
        return new AdminDriverResponse(driver.getId(), driver.getLogin(), driver.getFirstName(), driver.getLastName(),
                driver.getPhone(), driver.getStatus(), driver.getStatus().getLabel(), driver.isBlocked(), completedDeliveries, online);
    }
}
