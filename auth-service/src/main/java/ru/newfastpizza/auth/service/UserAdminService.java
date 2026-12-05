package ru.newfastpizza.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.auth.exception.LoginAlreadyExistsException;
import ru.newfastpizza.auth.mapper.UserMapper;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.auth.repository.UserRepository;

import java.util.UUID;

/** Операции над учётными записями, вызываемые другими сервисами (создание водителя, блокировка). */
@Service
@RequiredArgsConstructor
public class UserAdminService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    /**
     * Создаёт учётную запись с уже захешированным паролем.
     *
     * @param request данные учётной записи
     * @return созданный пользователь
     */
    @Transactional
    public InternalUserResponse create(InternalCreateUserRequest request) {
        String login = request.login().toLowerCase();
        if (userRepository.existsByLogin(login)) {
            throw new LoginAlreadyExistsException(login);
        }
        User user = new User();
        user.setLogin(login);
        user.setPasswordHash(request.passwordHash());
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setRole(request.role());
        return userMapper.toInternalResponse(userRepository.save(user));
    }

    /**
     * Блокирует или разблокирует пользователя.
     *
     * @param userId  идентификатор пользователя
     * @param blocked новое значение флага блокировки
     * @return обновлённые данные
     */
    @Transactional
    public InternalUserResponse setBlocked(UUID userId, boolean blocked) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));
        user.setBlocked(blocked);
        return userMapper.toInternalResponse(user);
    }
}
