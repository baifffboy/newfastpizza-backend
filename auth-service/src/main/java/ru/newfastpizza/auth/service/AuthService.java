package ru.newfastpizza.auth.service;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.newfastpizza.auth.dto.LoginRequest;
import ru.newfastpizza.auth.dto.RegisterRequest;
import ru.newfastpizza.auth.dto.TokenResponse;
import ru.newfastpizza.auth.dto.UserResponse;
import ru.newfastpizza.auth.exception.InvalidCredentialsException;
import ru.newfastpizza.auth.exception.LoginAlreadyExistsException;
import ru.newfastpizza.auth.exception.UserBlockedException;
import ru.newfastpizza.auth.mapper.UserMapper;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.auth.repository.UserRepository;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.security.Role;

import java.util.UUID;

/** Регистрация, вход, обновление токенов. */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;

    /**
     * Регистрирует клиента и сразу выдаёт токены.
     *
     * @param request данные регистрации
     * @return пара токенов
     */
    @Transactional
    public TokenResponse register(RegisterRequest request) {
        String login = request.login().toLowerCase();
        if (userRepository.existsByLogin(login)) {
            throw new LoginAlreadyExistsException(login);
        }
        User user = new User();
        user.setLogin(login);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setRole(Role.CUSTOMER);
        return issueTokens(userRepository.save(user));
    }

    /**
     * Вход по логину и паролю.
     *
     * @param request логин и пароль
     * @return пара токенов
     */
    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByLogin(request.login().toLowerCase())
                .orElseThrow(() -> new InvalidCredentialsException("Неверный логин или пароль"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Неверный логин или пароль");
        }
        if (user.isBlocked()) {
            throw new UserBlockedException();
        }
        return issueTokens(user);
    }

    /**
     * Обновляет пару токенов по refresh-токену.
     *
     * @param refreshToken refresh-токен
     * @return новая пара токенов
     */
    @Transactional(readOnly = true)
    public TokenResponse refresh(String refreshToken) {
        Claims claims = jwtService.parseRefreshToken(refreshToken);
        User user = userRepository.findById(UUID.fromString(claims.getSubject()))
                .orElseThrow(() -> new InvalidCredentialsException("Пользователь не найден"));
        if (user.isBlocked()) {
            throw new UserBlockedException();
        }
        return issueTokens(user);
    }

    /**
     * @param userId идентификатор пользователя
     * @return профиль
     */
    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return userRepository.findById(userId)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    private TokenResponse issueTokens(User user) {
        return new TokenResponse(
                jwtService.generateAccessToken(user),
                jwtService.generateRefreshToken(user),
                "Bearer",
                jwtService.accessTtlSeconds(),
                user.getId(),
                user.getRole());
    }
}
