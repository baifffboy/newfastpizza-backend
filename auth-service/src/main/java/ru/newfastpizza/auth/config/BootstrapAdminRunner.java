package ru.newfastpizza.auth.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.auth.repository.UserRepository;
import ru.newfastpizza.common.security.Role;

/** Создаёт первичного администратора при первом запуске (идемпотентно). */
@Slf4j
@Component
@RequiredArgsConstructor
public class BootstrapAdminRunner implements ApplicationRunner {

    private final BootstrapAdminProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            return;
        }
        String login = properties.login().toLowerCase();
        if (userRepository.existsByLogin(login)) {
            return;
        }
        User admin = new User();
        admin.setLogin(login);
        admin.setPasswordHash(passwordEncoder.encode(properties.password()));
        admin.setFirstName(properties.firstName());
        admin.setLastName(properties.lastName());
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);
        log.warn("Создан администратор '{}'. Смените пароль и отключите app.bootstrap-admin.enabled в продакшене", login);
    }
}
