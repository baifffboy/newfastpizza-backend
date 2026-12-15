package ru.newfastpizza.tracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;
import ru.newfastpizza.common.exception.ConflictException;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.security.Role;
import ru.newfastpizza.common.web.PageResponse;
import ru.newfastpizza.tracking.client.AuthClient;
import ru.newfastpizza.tracking.dto.ApplicationChecksRequest;
import ru.newfastpizza.tracking.dto.DriverApplicationRequest;
import ru.newfastpizza.tracking.dto.DriverApplicationResponse;
import ru.newfastpizza.tracking.dto.DriverResponse;
import ru.newfastpizza.tracking.mapper.DriverApplicationMapper;
import ru.newfastpizza.tracking.mapper.DriverMapper;
import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverApplication;
import ru.newfastpizza.tracking.model.DriverStatus;
import ru.newfastpizza.tracking.repository.DriverApplicationRepository;
import ru.newfastpizza.tracking.repository.DriverRepository;

import java.time.Instant;
import java.util.UUID;

/** Заявки водителей: подача, одобрение (создаёт учётную запись в auth-service) и отклонение. */
@Service
@RequiredArgsConstructor
public class DriverApplicationService {

    private final DriverApplicationRepository applicationRepository;
    private final DriverRepository driverRepository;
    private final AuthClient authClient;
    private final PasswordEncoder passwordEncoder;
    private final DriverApplicationMapper applicationMapper;
    private final DriverMapper driverMapper;

    /**
     * Подача заявки. Пароль сразу хешируется.
     *
     * @param request данные заявки
     * @return созданная заявка
     */
    @Transactional
    public DriverApplicationResponse submit(DriverApplicationRequest request) {
        String login = request.login().toLowerCase();
        if (driverRepository.existsByLoginIgnoreCase(login)
                || applicationRepository.existsByLoginIgnoreCaseAndStatus(login, ApplicationStatus.PENDING)) {
            throw new ConflictException("Логин '" + login + "' уже занят или по нему подана заявка");
        }
        DriverApplication application = new DriverApplication();
        application.setLogin(login);
        application.setFirstName(request.firstName().trim());
        application.setLastName(request.lastName().trim());
        application.setPhone(blankToNull(request.phone()));
        application.setCity(request.city().trim());
        application.setExperience(blankToNull(request.experience()));
        application.setLicenseCategory(blankToNull(request.licenseCategory()));
        application.setLicenseValidUntil(request.licenseValidUntil());
        application.setVehicle(request.vehicle().trim());
        application.setSchedule(blankToNull(request.schedule()));
        application.setAbout(blankToNull(request.about()));
        application.setDataConsentAt(Instant.now());
        application.setPasswordHash(passwordEncoder.encode(request.password()));
        return applicationMapper.toResponse(applicationRepository.save(application));
    }

    /**
     * @param status   фильтр по статусу (по умолчанию — ожидающие)
     * @param pageable страница
     * @return заявки
     */
    @Transactional(readOnly = true)
    public PageResponse<DriverApplicationResponse> list(ApplicationStatus status, Pageable pageable) {
        ApplicationStatus effective = status == null ? ApplicationStatus.PENDING : status;
        return PageResponse.of(applicationRepository.findByStatus(effective, pageable), applicationMapper::toResponse);
    }

    /**
     * Одобряет заявку: создаёт учётную запись водителя в auth-service и профиль водителя.
     *
     * @param adminId       администратор
     * @param applicationId заявка
     * @return созданный водитель
     */
    @Transactional
    public DriverResponse approve(UUID adminId, UUID applicationId) {
        DriverApplication application = findPending(applicationId);
        InternalUserResponse user = authClient.createUser(new InternalCreateUserRequest(
                application.getLogin(), application.getPasswordHash(),
                application.getFirstName(), application.getLastName(), Role.DRIVER));

        Driver driver = new Driver();
        driver.setId(user.id());
        driver.setLogin(application.getLogin());
        driver.setFirstName(application.getFirstName());
        driver.setLastName(application.getLastName());
        driver.setPhone(application.getPhone());
        driver.setStatus(DriverStatus.AT_BRANCH);

        application.setStatus(ApplicationStatus.APPROVED);
        application.setReviewedAt(Instant.now());
        application.setReviewedBy(adminId);
        return driverMapper.toResponse(driverRepository.save(driver));
    }

    /**
     * @param adminId       администратор
     * @param applicationId заявка
     * @param reason        причина (необязательно)
     * @return отклонённая заявка
     */
    @Transactional
    public DriverApplicationResponse reject(UUID adminId, UUID applicationId, String reason) {
        DriverApplication application = findPending(applicationId);
        application.setStatus(ApplicationStatus.REJECTED);
        application.setRejectionReason(reason);
        application.setReviewedAt(Instant.now());
        application.setReviewedBy(adminId);
        return applicationMapper.toResponse(application);
    }

    /**
     * Отметки администратора о проверках кандидата перед допуском к работе.
     * Менять можно только у заявки, которая ещё на рассмотрении.
     *
     * @param applicationId заявка
     * @param request       новые значения проверок ({@code null} — не менять)
     * @return заявка после изменения
     */
    @Transactional
    public DriverApplicationResponse updateChecks(UUID applicationId, ApplicationChecksRequest request) {
        DriverApplication application = findPending(applicationId);
        if (request.documentsCheck() != null) {
            application.setDocumentsCheck(request.documentsCheck());
        }
        if (request.medicalCheck() != null) {
            application.setMedicalCheck(request.medicalCheck());
        }
        if (request.skillsCheck() != null) {
            application.setSkillsCheck(request.skillsCheck());
        }
        return applicationMapper.toResponse(application);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private DriverApplication findPending(UUID id) {
        DriverApplication application = applicationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Заявка не найдена"));
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw new ConflictException("Заявка уже рассмотрена");
        }
        return application;
    }
}
