package ru.newfastpizza.common.web;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Стабильное JSON-представление страницы (вместо {@code PageImpl}, чей формат не гарантируется).
 *
 * @param content       элементы страницы
 * @param page          номер страницы (с нуля)
 * @param size          размер страницы
 * @param totalElements всего элементов
 * @param totalPages    всего страниц
 * @param <T>           тип элемента
 */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    /**
     * Преобразует страницу сущностей в страницу DTO.
     *
     * @param page   страница Spring Data
     * @param mapper функция преобразования элемента
     * @param <E>    тип исходного элемента
     * @param <T>    тип DTO
     * @return страница DTO
     */
    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }
}
