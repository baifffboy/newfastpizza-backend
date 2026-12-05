package ru.newfastpizza.tracking.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.model.Driver;

/** Преобразования водителя. */
@Mapper(componentModel = "spring")
public interface DriverMapper {

    @Mapping(target = "statusLabel", expression = "java(driver.getStatus().getLabel())")
    DriverResponse toResponse(Driver driver);
}
