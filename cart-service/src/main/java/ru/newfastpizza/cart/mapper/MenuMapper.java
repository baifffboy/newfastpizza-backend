package ru.newfastpizza.cart.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import ru.newfastpizza.cart.dto.MenuItemRequest;
import ru.newfastpizza.cart.dto.MenuItemResponse;
import ru.newfastpizza.cart.model.MenuItem;

/** Преобразования меню. */
@Mapper(componentModel = "spring")
public interface MenuMapper {

    MenuItemResponse toResponse(MenuItem item);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    MenuItem toEntity(MenuItemRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "active", ignore = true)
    void update(@MappingTarget MenuItem item, MenuItemRequest request);
}
