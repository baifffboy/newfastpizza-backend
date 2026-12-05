package ru.newfastpizza.cart;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Контракт меню, на который опирается фронтенд (NewFastPizza-frontend, src/App.tsx):
 * те же id, названия, цены и порядок ингредиентов (от порядка зависят CSS-подписи на hero-блоке).
 */
class MenuApiIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("GET /api/menu: четыре пиццы из миграции в том же виде, что захардкожено во фронтенде")
    void menuMatchesFrontendData() throws Exception {
        mvc.perform(get("/api/menu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].name").value("Маргарита"))
                .andExpect(jsonPath("$[0].price").value(549.0))
                .andExpect(jsonPath("$[0].description").value("Томатный соус, моцарелла, свежий базилик"))
                .andExpect(jsonPath("$[0].imageKey").value("pizza-margherita"))
                .andExpect(jsonPath("$[0].ingredients[0]").value("Моцарелла"))
                .andExpect(jsonPath("$[0].ingredients[1]").value("Базилик"))
                .andExpect(jsonPath("$[0].ingredients[2]").value("Томатный соус"))
                .andExpect(jsonPath("$[0].ingredients[3]").value("Оливковое масло"))
                .andExpect(jsonPath("$[1].name").value("Пепперони"))
                .andExpect(jsonPath("$[1].price").value(599.0))
                .andExpect(jsonPath("$[1].imageKey").value("pizza-pepperoni"))
                .andExpect(jsonPath("$[2].name").value("Четыре сыра"))
                .andExpect(jsonPath("$[2].price").value(649.0))
                .andExpect(jsonPath("$[2].imageKey").value("pizza-four-cheese"))
                .andExpect(jsonPath("$[3].name").value("Ветчина и грибы"))
                .andExpect(jsonPath("$[3].price").value(599.0))
                .andExpect(jsonPath("$[3].imageKey").value("pizza-ham-mushroom"));
    }

    @Test
    @DisplayName("GET /api/menu/{id} отдаёт одну пиццу, несуществующая → 404 в едином формате")
    void singlePizzaAndNotFound() throws Exception {
        mvc.perform(get("/api/menu/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Четыре сыра"));

        mvc.perform(get("/api/menu/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").exists());
    }
}
