package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.common.exception.BadRequestException;
import ru.newfastpizza.tracking.client.YandexGeocoderClient;
import ru.newfastpizza.tracking.dto.ResolvedPoint;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GeocodingServiceTest {

    @Mock
    private YandexGeocoderClient geocoderClient;

    @InjectMocks
    private GeocodingService geocodingService;

    @Test
    @DisplayName("Координаты выбранной на карте точки имеют приоритет: геокодер не вызывается")
    void coordinatesWinOverAddress() {
        ResolvedPoint point = geocodingService.resolve("ул. Окская, 1", 56.33, 44.01);

        assertThat(point.latitude()).isEqualTo(56.33);
        assertThat(point.longitude()).isEqualTo(44.01);
        assertThat(point.address()).isEqualTo("ул. Окская, 1");
        verifyNoInteractions(geocoderClient);
    }

    @Test
    @DisplayName("Только адрес → координаты определяет геокодер")
    void addressOnlyUsesGeocoder() {
        when(geocoderClient.geocode("ул. Окская, 1")).thenReturn(Optional.of(new ResolvedPoint(56.31, 43.99, "Нижний Новгород, ул. Окская, 1")));

        ResolvedPoint point = geocodingService.resolve("  ул. Окская, 1 ", null, null);

        assertThat(point.latitude()).isEqualTo(56.31);
        assertThat(point.address()).isEqualTo("Нижний Новгород, ул. Окская, 1");
    }

    @Test
    @DisplayName("Ни адреса, ни координат → BadRequestException")
    void nothingProvided() {
        assertThatThrownBy(() -> geocodingService.resolve(" ", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> geocodingService.resolve(null, 56.3, null)).isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Адрес не найден геокодером → понятная ошибка 400")
    void addressNotFound() {
        when(geocoderClient.geocode("абракадабра")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> geocodingService.resolve("абракадабра", null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Адрес не найден");
    }
}
