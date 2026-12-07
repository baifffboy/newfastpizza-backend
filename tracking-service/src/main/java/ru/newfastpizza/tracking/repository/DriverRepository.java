package ru.newfastpizza.tracking.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.newfastpizza.tracking.model.Driver;
import ru.newfastpizza.tracking.model.DriverStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Доступ к водителям. */
public interface DriverRepository extends JpaRepository<Driver, UUID> {

    boolean existsByLoginIgnoreCase(String login);

    long countByBlockedTrue();

    long countByStatusAndBlockedFalse(DriverStatus status);

    List<Driver> findByStatusAndBlockedFalse(DriverStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Driver d where d.id = :id")
    Optional<Driver> findByIdForUpdate(@Param("id") UUID id);
}
