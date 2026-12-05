package ru.newfastpizza.tracking.mapper;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.newfastpizza.tracking.dto.DeliveryResponse;
import ru.newfastpizza.tracking.dto.GeoPoint;
import ru.newfastpizza.tracking.model.Delivery;

import java.util.List;

/** Преобразования доставки и (де)сериализация маршрута (JSON-массив пар [широта, долгота]). */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryMapper {

    private static final TypeReference<List<double[]>> POLYLINE_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public DeliveryResponse toResponse(Delivery delivery) {
        return new DeliveryResponse(
                delivery.getId(),
                delivery.getOrderId(),
                delivery.getStatus(),
                delivery.getAddressText(),
                delivery.getLatitude(),
                delivery.getLongitude(),
                delivery.getCustomerPhone(),
                delivery.getTotalAmount(),
                delivery.getDistanceMeters(),
                delivery.getEtaMinutes(),
                readRoute(delivery));
    }

    /**
     * @param polyline точки маршрута
     * @return JSON для хранения в БД
     */
    public String writePolyline(List<double[]> polyline) {
        try {
            return objectMapper.writeValueAsString(polyline);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось сериализовать маршрут", e);
        }
    }

    /**
     * @param delivery доставка
     * @return маршрут доставки (пустой список, если не сохранён)
     */
    public List<GeoPoint> readRoute(Delivery delivery) {
        String json = delivery.getRoutePolyline();
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, POLYLINE_TYPE).stream()
                    .map(p -> new GeoPoint(p[0], p[1]))
                    .toList();
        } catch (JsonProcessingException e) {
            log.warn("Повреждён маршрут доставки {}", delivery.getId());
            return List.of();
        }
    }
}
