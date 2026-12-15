package ru.newfastpizza.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.http.Cookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Основные сценарии auth-service на реальной БД. */
class AuthFlowIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String uniqueLogin() {
        return "user" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions postJson(String url, Map<String, ?> body) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private Map<String, String> registration(String login) {
        return Map.of("login", login, "password", "password123", "firstName", "Иван", "lastName", "Петров");
    }

    @Test
    @DisplayName("Клиент: регистрация → профиль → вход → обновление токенов")
    void customerRegistersLogsInAndRefreshes() throws Exception {
        String login = uniqueLogin();

        String registered = postJson("/api/auth/register", registration(login.toUpperCase()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andReturn().getResponse().getContentAsString();
        String userId = JsonPath.read(registered, "$.userId");

        mvc.perform(get("/api/auth/me").header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value(login))
                .andExpect(jsonPath("$.firstName").value("Иван"))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String loggedIn = postJson("/api/auth/login", Map.of("login", login, "password", "password123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andReturn().getResponse().getContentAsString();
        String refreshToken = JsonPath.read(loggedIn, "$.refreshToken");

        postJson("/api/auth/refresh", Map.of("refreshToken", refreshToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.accessToken", not(emptyString())));
    }

    @Test
    @DisplayName("Сессия переживает перезагрузку: вход ставит HttpOnly-cookie, refresh без тела работает по cookie")
    void sessionIsRestoredFromRefreshCookie() throws Exception {
        String login = uniqueLogin();
        postJson("/api/auth/register", registration(login)).andExpect(status().isCreated());

        var loginResult = postJson("/api/auth/login", Map.of("login", login, "password", "password123"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth")))
                .andReturn();
        String refreshToken = JsonPath.read(loginResult.getResponse().getContentAsString(), "$.refreshToken");

        // «Перезагрузка страницы»: токена в памяти нет, есть только cookie, тела запроса нет
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refresh_token", refreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=")));
    }

    @Test
    @DisplayName("Refresh без тела и без cookie → 401")
    void refreshWithoutBodyAndCookieIsUnauthorized() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Выход удаляет cookie с refresh-токеном")
    void logoutClearsRefreshCookie() throws Exception {
        mvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refresh_token=;")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
    }

    @Test
    @DisplayName("Логин регистронезависим: повторная регистрация → 409")
    void duplicateLoginIsConflict() throws Exception {
        String login = uniqueLogin();
        postJson("/api/auth/register", registration(login)).andExpect(status().isCreated());

        postJson("/api/auth/register", registration(login.toUpperCase()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Невалидные данные регистрации → 400 со списком полей")
    void validationErrorsAreReported() throws Exception {
        postJson("/api/auth/register", Map.of("login", "a b", "password", "short", "firstName", "", "lastName", "Петров"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details", hasItem(org.hamcrest.Matchers.startsWith("password:"))))
                .andExpect(jsonPath("$.details", hasItem(org.hamcrest.Matchers.startsWith("login:"))));
    }

    @Test
    @DisplayName("Неверный пароль и неизвестный логин → 401 с одинаковым сообщением")
    void badCredentialsGiveSameAnswer() throws Exception {
        String login = uniqueLogin();
        postJson("/api/auth/register", registration(login)).andExpect(status().isCreated());

        postJson("/api/auth/login", Map.of("login", login, "password", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Неверный логин или пароль"));
        postJson("/api/auth/login", Map.of("login", "nobody-" + login, "password", "password123"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Неверный логин или пароль"));
    }

    @Test
    @DisplayName("Access-токен нельзя использовать как refresh")
    void accessTokenIsNotAcceptedAsRefresh() throws Exception {
        String registered = postJson("/api/auth/register", registration(uniqueLogin()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(registered, "$.accessToken");

        postJson("/api/auth/refresh", Map.of("refreshToken", accessToken)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Запрос профиля без заголовка X-User-Id (минуя шлюз) → 401")
    void profileWithoutIdentityHeaderIsUnauthorized() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Первичный администратор создаётся при старте и может войти")
    void bootstrapAdminCanLogIn() throws Exception {
        postJson("/api/auth/login", Map.of("login", "admin", "password", "ChangeMe123!"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    @DisplayName("Водитель: создание через внутренний API → вход → блокировка (вход и refresh запрещены) → разблокировка")
    void driverAccountLifecycle() throws Exception {
        String login = uniqueLogin();
        Map<String, String> create = Map.of("login", login, "passwordHash", passwordEncoder.encode("driverPass1"),
                "firstName", "Пётр", "lastName", "Сидоров", "role", "DRIVER");

        String created = postJson("/internal/users", create)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("DRIVER"))
                .andExpect(jsonPath("$.blocked").value(false))
                .andReturn().getResponse().getContentAsString();
        String driverId = JsonPath.read(created, "$.id");
        postJson("/internal/users", create).andExpect(status().isConflict());

        String loggedIn = postJson("/api/auth/login", Map.of("login", login, "password", "driverPass1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DRIVER"))
                .andReturn().getResponse().getContentAsString();
        String refreshToken = JsonPath.read(loggedIn, "$.refreshToken");

        mvc.perform(post("/internal/users/{id}/block", driverId)).andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(true));
        postJson("/api/auth/login", Map.of("login", login, "password", "driverPass1")).andExpect(status().isForbidden());
        postJson("/api/auth/refresh", Map.of("refreshToken", refreshToken)).andExpect(status().isForbidden());

        mvc.perform(post("/internal/users/{id}/unblock", driverId)).andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(false));
        postJson("/api/auth/login", Map.of("login", login, "password", "driverPass1")).andExpect(status().isOk());
    }
}
