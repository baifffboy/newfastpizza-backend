package ru.newfastpizza.tracking;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;
import ru.newfastpizza.common.security.Role;
import ru.newfastpizza.tracking.model.ApplicationStatus;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Регистрация водителей: заявка → решение администратора → учётная запись и профиль водителя. */
class DriverApplicationIT extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String uniqueLogin() {
        return "drv" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions submit(String login) throws Exception {
        return mvc.perform(post("/api/drivers/applications").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "lastName", "Сидоров", "firstName", "Пётр", "login", login, "password", "password123",
                        "city", "Нижний Новгород", "vehicle", "Личный автомобиль", "licenseCategory", "B",
                        "dataConsent", true))));
    }

    private String applicationId(String login) {
        return applicationRepository.findByStatus(ApplicationStatus.PENDING, org.springframework.data.domain.Pageable.unpaged())
                .stream().filter(a -> a.getLogin().equals(login)).findFirst().orElseThrow().getId().toString();
    }

    @Test
    @DisplayName("Заявка → одобрение: пароль хранится только хешем, в auth-service создаётся DRIVER, водитель появляется в списке")
    void approvedApplicationCreatesDriver() throws Exception {
        String login = uniqueLogin();
        UUID adminId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();

        submit(login).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        submit(login.toUpperCase()).andExpect(status().isConflict());

        mvc.perform(get("/api/admin/driver-applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].login", hasItem(login)));

        String applicationId = applicationId(login);
        assertThat(applicationRepository.findById(UUID.fromString(applicationId)).orElseThrow().getPasswordHash())
                .isNotEqualTo("password123").startsWith("$2");

        when(authClient.createUser(any(InternalCreateUserRequest.class)))
                .thenReturn(new InternalUserResponse(driverId, login, Role.DRIVER, false));
        mvc.perform(post("/api/admin/driver-applications/{id}/approve", applicationId).header("X-User-Id", adminId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(driverId.toString()))
                .andExpect(jsonPath("$.status").value("AT_BRANCH"))
                .andExpect(jsonPath("$.statusLabel").value("в филиале"))
                .andExpect(jsonPath("$.blocked").value(false));

        ArgumentCaptor<InternalCreateUserRequest> captor = ArgumentCaptor.forClass(InternalCreateUserRequest.class);
        verify(authClient).createUser(captor.capture());
        assertThat(captor.getValue().role()).isEqualTo(Role.DRIVER);
        assertThat(passwordEncoder.matches("password123", captor.getValue().passwordHash())).isTrue();

        mvc.perform(get("/api/admin/drivers")).andExpect(jsonPath("$.content[*].login", hasItem(login)));
        mvc.perform(get("/api/admin/driver-applications")).andExpect(jsonPath("$.content[*].login", not(hasItem(login))));
        mvc.perform(post("/api/admin/driver-applications/{id}/approve", applicationId).header("X-User-Id", adminId))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Отклонённая заявка получает причину и не может быть одобрена")
    void rejectedApplication() throws Exception {
        String login = uniqueLogin();
        submit(login).andExpect(status().isCreated());
        String applicationId = applicationId(login);

        mvc.perform(post("/api/admin/driver-applications/{id}/reject", applicationId)
                        .header("X-User-Id", UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Не хватает документов\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Не хватает документов"));

        mvc.perform(post("/api/admin/driver-applications/{id}/approve", applicationId).header("X-User-Id", UUID.randomUUID()))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/admin/drivers")).andExpect(jsonPath("$.content[*].login", not(hasItem(login))));
    }

    @Test
    @DisplayName("Анкета кандидата сохраняется, администратор отмечает проверки перед допуском")
    void applicationProfileAndChecks() throws Exception {
        String login = uniqueLogin();
        submit(login).andExpect(status().isCreated())
                .andExpect(jsonPath("$.city").value("Нижний Новгород"))
                .andExpect(jsonPath("$.vehicle").value("Личный автомобиль"))
                .andExpect(jsonPath("$.dataConsentAt").isNotEmpty())
                .andExpect(jsonPath("$.medicalCheck").value("NOT_CHECKED"));
        String id = applicationId(login);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                                "/api/admin/driver-applications/" + id + "/checks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentsCheck\":\"PASSED\",\"medicalCheck\":\"FAILED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentsCheck").value("PASSED"))
                .andExpect(jsonPath("$.medicalCheck").value("FAILED"))
                .andExpect(jsonPath("$.skillsCheck").value("NOT_CHECKED"));
    }

    @Test
    @DisplayName("Заявка без согласия на обработку персональных данных → 400")
    void applicationWithoutConsent() throws Exception {
        mvc.perform(post("/api/drivers/applications").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lastName", "Сидоров", "firstName", "Пётр", "login", uniqueLogin(), "password", "password123",
                                "city", "Нижний Новгород", "vehicle", "Велосипед", "dataConsent", false))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Невалидная заявка (короткий пароль, плохой логин) → 400")
    void invalidApplication() throws Exception {
        mvc.perform(post("/api/drivers/applications").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "lastName", "Сидоров", "firstName", "Пётр", "login", "a b", "password", "123"))))
                .andExpect(status().isBadRequest());
    }
}
