package ru.newfastpizza.tracking.mapper;

import org.mapstruct.Mapper;
import ru.newfastpizza.tracking.dto.DriverApplicationResponse;
import ru.newfastpizza.tracking.model.DriverApplication;

/** Преобразования заявок водителей. */
@Mapper
public interface DriverApplicationMapper {

    DriverApplicationResponse toResponse(DriverApplication application);
}
