package ru.newfastpizza.cart.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.cart.dto.MenuItemRequest;
import ru.newfastpizza.cart.dto.MenuItemResponse;
import ru.newfastpizza.cart.mapper.MenuMapper;
import ru.newfastpizza.cart.model.MenuItem;
import ru.newfastpizza.cart.repository.MenuItemRepository;
import ru.newfastpizza.common.exception.NotFoundException;

import java.util.List;

/** Каталог пицц: чтение для клиентов, управление для администратора. */
@Service
@RequiredArgsConstructor
public class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final MenuMapper menuMapper;

    /** @return активные позиции меню */
    @Transactional(readOnly = true)
    public List<MenuItemResponse> list() {
        return menuItemRepository.findAllByActiveTrueOrderById().stream().map(menuMapper::toResponse).toList();
    }

    /**
     * @param id идентификатор позиции
     * @return позиция меню
     */
    @Transactional(readOnly = true)
    public MenuItemResponse get(Long id) {
        return menuMapper.toResponse(findActive(id));
    }

    /**
     * @param request данные новой позиции
     * @return созданная позиция
     */
    @Transactional
    public MenuItemResponse create(MenuItemRequest request) {
        MenuItem item = menuMapper.toEntity(request);
        item.setActive(true);
        return menuMapper.toResponse(menuItemRepository.save(item));
    }

    /**
     * @param id      идентификатор позиции
     * @param request новые данные
     * @return обновлённая позиция
     */
    @Transactional
    public MenuItemResponse update(Long id, MenuItemRequest request) {
        MenuItem item = findActive(id);
        menuMapper.update(item, request);
        return menuMapper.toResponse(item);
    }

    /**
     * Скрывает позицию из меню (история заказов сохраняется).
     *
     * @param id идентификатор позиции
     */
    @Transactional
    public void deactivate(Long id) {
        findActive(id).setActive(false);
    }

    private MenuItem findActive(Long id) {
        return menuItemRepository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new NotFoundException("Позиция меню " + id + " не найдена"));
    }
}
