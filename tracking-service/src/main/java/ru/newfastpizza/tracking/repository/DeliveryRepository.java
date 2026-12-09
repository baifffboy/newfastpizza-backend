package ru.newfastpizza.tracking.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.newfastpizza.tracking.model.Delivery;
import ru.newfastpizza.tracking.model.DeliveryStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Доступ к доставкам. */
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    Optional<Delivery> findByOrderId(UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d where d.orderId = :orderId")
    Optional<Delivery> findByOrderIdForUpdate(@Param("orderId") UUID orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Delivery d where d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") UUID id);

    Optional<Delivery> findFirstByDriverIdAndStatusIn(UUID driverId, Collection<DeliveryStatus> statuses);

    boolean existsByDriverIdAndStatusIn(UUID driverId, Collection<DeliveryStatus> statuses);

    Page<Delivery> findByDriverId(UUID driverId, Pageable pageable);

    /** Число доставок в заданном статусе по каждому водителю из списка: пары {@code [driverId, count]}. */
    @Query("select d.driverId, count(d) from Delivery d where d.driverId in :driverIds and d.status = :status group by d.driverId")
    List<Object[]> countByDriverIds(@Param("driverIds") Collection<UUID> driverIds, @Param("status") DeliveryStatus status);

    List<Delivery> findByStatusOrderByCreatedAtAsc(DeliveryStatus status);

    List<Delivery> findByStatusAndAssignedAtBefore(DeliveryStatus status, Instant threshold);
}
