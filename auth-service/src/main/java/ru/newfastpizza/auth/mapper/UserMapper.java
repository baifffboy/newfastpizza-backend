package ru.newfastpizza.auth.mapper;

import org.mapstruct.Mapper;
import ru.newfastpizza.auth.dto.UserResponse;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.common.contract.InternalUserResponse;

/** Преобразования {@link User} ↔ DTO. */
@Mapper(componentModel = "spring")
public interface UserMapper {

    UserResponse toResponse(User user);

    InternalUserResponse toInternalResponse(User user);
}
