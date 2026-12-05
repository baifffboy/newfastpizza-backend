package ru.newfastpizza.cart;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Корзина: сумму считает сервер, у каждого клиента своя корзина. */
class CartApiIT extends AbstractIntegrationTest {

    private static final String USER = "X-User-Id";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;

    private ResultActions add(UUID customer, int menuItemId, int quantity) throws Exception {
        return mvc.perform(post("/api/cart/items").header(USER, customer).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("menuItemId", menuItemId, "quantity", quantity))));
    }

    @Test
    @DisplayName("Жизненный цикл корзины: добавить, прибавить, изменить количество, удалить, очистить")
    void cartLifecycle() throws Exception {
        UUID customer = UUID.randomUUID();

        add(customer, 1, 2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.total").value(1098.0));
        add(customer, 1, 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items", hasSize(1)));
        add(customer, 3, 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.itemsCount").value(4))
                .andExpect(jsonPath("$.total").value(2296.0));

        mvc.perform(get("/api/cart").header(USER, customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].menuItemId").value(1))
                .andExpect(jsonPath("$.items[0].name").value("Маргарита"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(549.0))
                .andExpect(jsonPath("$.items[0].lineTotal").value(1647.0))
                .andExpect(jsonPath("$.items[1].menuItemId").value(3));

        mvc.perform(patch("/api/cart/items/1").header(USER, customer).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1198.0));
        mvc.perform(patch("/api/cart/items/1").header(USER, customer).contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)));
        mvc.perform(delete("/api/cart/items/3").header(USER, customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));

        add(customer, 2, 1).andExpect(status().isCreated());
        mvc.perform(delete("/api/cart").header(USER, customer)).andExpect(status().isNoContent());
        mvc.perform(get("/api/cart").header(USER, customer))
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    @DisplayName("Корзина у каждого клиента своя")
    void cartsAreIsolated() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        add(first, 1, 2).andExpect(status().isCreated());

        mvc.perform(get("/api/cart").header(USER, second)).andExpect(jsonPath("$.items", hasSize(0)));
    }

    @Test
    @DisplayName("Неизвестная пицца → 404; количество вне 1..20 → 400; суммарно больше 20 → 400")
    void invalidInput() throws Exception {
        UUID customer = UUID.randomUUID();

        add(customer, 999, 1).andExpect(status().isNotFound());
        add(customer, 1, 0).andExpect(status().isBadRequest());
        add(customer, 1, 21).andExpect(status().isBadRequest());

        add(customer, 1, 20).andExpect(status().isCreated());
        add(customer, 1, 1).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Запрос без X-User-Id (минуя шлюз) → 401")
    void identityIsRequired() throws Exception {
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
    }
}
