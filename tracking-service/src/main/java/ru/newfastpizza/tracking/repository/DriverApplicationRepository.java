package ru.newfastpizza.tracking.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.tracking.model.ApplicationStatus;
import ru.newfastpizza.tracking.model.DriverApplication;

import java.util.UUID;

/** Доступ к заявкам водителей. */
public interface DriverApplicationRepository extends JpaRepository<DriverApplication, UUID> {

    Page<DriverApplication> findByStatus(ApplicationStatus status, Pageable pageable);

    long countByStatus(ApplicationStatus status);

    boolean existsByLoginIgnoreCaseAndStatus(String login, ApplicationStatus status);
}
