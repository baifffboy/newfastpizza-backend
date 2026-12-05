package ru.newfastpizza.tracking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Внутренний расчёт доставки для cart-service (без ключа Яндекса — приближённый режим). */
class DeliveryEstimateIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private org.springframework.test.web.servlet.ResultActions estimate(String body) throws Exception {
        return mvc.perform(post("/internal/delivery/estimate").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("По координатам: расстояние от филиала > 0, время = приготовление (≥ 15 мин) + дорога")
    void estimateByCoordinates() throws Exception {
        estimate("{\"latitude\":56.34,\"longitude\":44.02}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.latitude").value(56.34))
                .andExpect(jsonPath("$.longitude").value(44.02))
                .andExpect(jsonPath("$.distanceMeters", greaterThan(0)))
                .andExpect(jsonPath("$.etaMinutes", greaterThanOrEqualTo(16)));
    }

    @Test
    @DisplayName("Только адрес без ключа Яндекса: понятный 503 (геокодер недоступен), а не 500")
    void addressWithoutGeocoderKey() throws Exception {
        estimate("{\"address\":\"Нижний Новгород, ул. Окская, 1\"}")
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message", containsString("Геокодер не настроен")));
    }

    @Test
    @DisplayName("Ни адреса, ни координат → 400")
    void nothingProvided() throws Exception {
        estimate("{}").andExpect(status().isBadRequest());
    }
}
