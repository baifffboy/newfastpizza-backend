package ru.newfastpizza.tracking.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.security.Role;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.dto.DriverApplicationRequest;
import ru.newfastpizza.tracking.dto.DriverApplicationResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.mapper.DriverApplicationMapperImpl;
import ru.newfastpizza.tracking.mapper.DriverMapperImpl;
import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverApplication;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DriverApplicationRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriverApplicationServiceTest {

    private static final UUID ADMIN = UUID.randomUUID();

    @Mock
    private DriverApplicationRepository applicationRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private AuthClient authClient;
    @Mock
    private PasswordEncoder passwordEncoder;

    private DriverApplicationService service;

    @BeforeEach
    void setUp() {
        service = new DriverApplicationService(applicationRepository, driverRepository, authClient, passwordEncoder,
                new DriverApplicationMapperImpl(), new DriverMapperImpl());
    }

    private DriverApplication pendingApplication() {
        DriverApplication application = new DriverApplication();
        application.setId(UUID.randomUUID());
        application.setLogin("driver1");
        application.setFirstName("Пётр");
        application.setLastName("Сидоров");
        application.setPasswordHash("bcrypt-hash");
        return application;
    }

    @Test
    @DisplayName("Заявка: логин в нижнем регистре, пароль хранится только хешем, статус PENDING")
    void submitStoresHashedPassword() {
        when(driverRepository.existsByLoginIgnoreCase("driver1")).thenReturn(false);
        when(applicationRepository.existsByLoginIgnoreCaseAndStatus("driver1", ApplicationStatus.PENDING)).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("bcrypt-hash");
        when(applicationRepository.save(any(DriverApplication.class))).then(returnsFirstArg());

        DriverApplicationResponse response = service.submit(new DriverApplicationRequest(" Сидоров ", "Пётр", "Driver1", "password123", "+79990000000",
                " Нижний Новгород ", "2 года", "B", java.time.LocalDate.now().plusYears(3), "Личный автомобиль",
                "Смены 2/2", "Работал курьером", true));

        ArgumentCaptor<DriverApplication> captor = ArgumentCaptor.forClass(DriverApplication.class);
        verify(applicationRepository).save(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("driver1");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(captor.getValue().getLastName()).isEqualTo("Сидоров");
        assertThat(captor.getValue().getCity()).isEqualTo("Нижний Новгород");
        assertThat(captor.getValue().getVehicle()).isEqualTo("Личный автомобиль");
        assertThat(captor.getValue().getDataConsentAt()).isNotNull();
        assertThat(response.documentsCheck()).isEqualTo(ru.newfastpizza.tracking.model.CheckStatus.NOT_CHECKED);
        assertThat(response.status()).isEqualTo(ApplicationStatus.PENDING);
    }

    @Test
    @DisplayName("Логин уже занят водителем или ожидающей заявкой → ConflictException")
    void duplicateLoginIsRejected() {
        when(driverRepository.existsByLoginIgnoreCase("driver1")).thenReturn(true);

        assertThatThrownBy(() -> service.submit(new DriverApplicationRequest("С", "П", "driver1", "password123", null,
                "Нижний Новгород", null, null, null, "Велосипед", null, null, true)))
                .isInstanceOf(ConflictException.class);
        verify(applicationRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    @DisplayName("Одобрение: в auth-service создаётся учётка DRIVER с хешем из заявки, водитель получает id учётки")
    void approveCreatesAccountAndDriver() {
        DriverApplication application = pendingApplication();
        UUID userId = UUID.randomUUID();
        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));
        when(authClient.createUser(any(InternalCreateUserRequest.class)))
                .thenReturn(new InternalUserResponse(userId, "driver1", Role.DRIVER, false));
        when(driverRepository.save(any(Driver.class))).then(returnsFirstArg());

        DriverResponse response = service.approve(ADMIN, application.getId());

        ArgumentCaptor<InternalCreateUserRequest> captor = ArgumentCaptor.forClass(InternalCreateUserRequest.class);
        verify(authClient).createUser(captor.capture());
        assertThat(captor.getValue().role()).isEqualTo(Role.DRIVER);
        assertThat(captor.getValue().passwordHash()).isEqualTo("bcrypt-hash");
        assertThat(captor.getValue().login()).isEqualTo("driver1");
        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.status()).isEqualTo(DriverStatus.AT_BRANCH);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN);
    }

    @Test
    @DisplayName("Уже рассмотренную заявку одобрить повторно нельзя, auth-service не вызывается")
    void alreadyReviewedApplicationCannotBeApprovedAgain() {
        DriverApplication application = pendingApplication();
        application.setStatus(ApplicationStatus.REJECTED);
        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));

        assertThatThrownBy(() -> service.approve(ADMIN, application.getId())).isInstanceOf(ConflictException.class);
        verifyNoInteractions(authClient);
    }

    @Test
    @DisplayName("auth-service отказал (логин занят): профиль водителя не создаётся")
    void authFailureDoesNotCreateDriver() {
        DriverApplication application = pendingApplication();
        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));
        when(authClient.createUser(any())).thenThrow(new ConflictException("Логин занят"));

        assertThatThrownBy(() -> service.approve(ADMIN, application.getId())).isInstanceOf(ConflictException.class);
        verify(driverRepository, never()).save(any());
    }

    @Test
    @DisplayName("Отклонение сохраняет причину и администратора")
    void rejectStoresReason() {
        DriverApplication application = pendingApplication();
        when(applicationRepository.findById(application.getId())).thenReturn(Optional.of(application));

        DriverApplicationResponse response = service.reject(ADMIN, application.getId(), "Не хватает документов");

        assertThat(response.status()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(response.rejectionReason()).isEqualTo("Не хватает документов");
        assertThat(application.getReviewedBy()).isEqualTo(ADMIN);
    }

    @Test
    @DisplayName("Несуществующая заявка → NotFoundException")
    void unknownApplication() {
        UUID id = UUID.randomUUID();
        when(applicationRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.approve(ADMIN, id)).isInstanceOf(NotFoundException.class);
    }
}
