package ru.newfastpizza.tracking.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Заявка водителя на регистрацию. Пароль хранится только в виде BCrypt-хеша. */
@Entity
@Table(name = "driver_application")
@Getter
@Setter
@NoArgsConstructor
public class DriverApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 64)
    private String login;

    @Column(length = 20)
    private String phone;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String experience;

    @Column(name = "license_category", length = 20)
    private String licenseCategory;

    @Column(name = "license_valid_until")
    private LocalDate licenseValidUntil;

    @Column(length = 100)
    private String vehicle;

    @Column(length = 100)
    private String schedule;

    @Column(length = 1000)
    private String about;

    /** Момент, когда кандидат дал согласие на обработку персональных данных. */
    @Column(name = "data_consent_at")
    private Instant dataConsentAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "documents_check", nullable = false, length = 20)
    private CheckStatus documentsCheck = CheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "medical_check", nullable = false, length = 20)
    private CheckStatus medicalCheck = CheckStatus.NOT_CHECKED;

    @Enumerated(EnumType.STRING)
    @Column(name = "skills_check", nullable = false, length = 20)
    private CheckStatus skillsCheck = CheckStatus.NOT_CHECKED;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
