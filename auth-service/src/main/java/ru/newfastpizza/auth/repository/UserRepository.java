package ru.newfastpizza.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.newfastpizza.auth.model.User;

import java.util.Optional;
import java.util.UUID;

/** Доступ к учётным записям. */
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByLogin(String login);

    boolean existsByLogin(String login);
}
