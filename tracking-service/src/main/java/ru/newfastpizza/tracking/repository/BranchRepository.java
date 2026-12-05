package ru.newfastpizza.tracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.tracking.model.Branch;

import java.util.Optional;

/** Доступ к филиалам. */
public interface BranchRepository extends JpaRepository<Branch, Long> {

    Optional<Branch> findFirstByOrderByIdAsc();
}
