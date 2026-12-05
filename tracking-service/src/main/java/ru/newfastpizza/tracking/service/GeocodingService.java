package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.tracking.client.YandexGeocoderClient;
import ru.newfastpizza.tracking.dto.ResolvedPoint;

/** Определение координат точки доставки: переданные координаты имеют приоритет над адресом. */
@Service
@RequiredArgsConstructor
public class GeocodingService {

    private final YandexGeocoderClient geocoderClient;

    /**
     * @param address   адрес текстом (может быть пустым)
     * @param latitude  широта (может быть {@code null})
     * @param longitude долгота (может быть {@code null})
     * @return точка доставки
     */
    public ResolvedPoint resolve(String address, Double latitude, Double longitude) {
        boolean hasAddress = address != null && !address.isBlank();
        if (latitude != null && longitude != null) {
            return new ResolvedPoint(latitude, longitude, hasAddress ? address.trim() : null);
        }
        if (!hasAddress) {
            throw new BadRequestException("Укажите адрес или координаты точки доставки");
        }
        return geocoderClient.geocode(address.trim())
                .orElseThrow(() -> new BadRequestException("Адрес не найден: уточните адрес или выберите точку на карте"));
    }
}
