package ru.newfastpizza.auth.service;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.newfastpizza.auth.dto.LoginRequest;
import ru.newfastpizza.auth.dto.RegisterRequest;
import ru.newfastpizza.auth.dto.TokenResponse;
import ru.newfastpizza.auth.exception.InvalidCredentialsException;
import ru.newfastpizza.auth.exception.LoginAlreadyExistsException;
import ru.newfastpizza.auth.exception.UserBlockedException;
import ru.newfastpizza.auth.mapper.UserMapper;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.auth.repository.UserRepository;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.security.Role;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private AuthService authService;

    private User user(boolean blocked) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setLogin("ivan");
        user.setPasswordHash("hash");
        user.setRole(Role.CUSTOMER);
        user.setBlocked(blocked);
        return user;
    }

    private void stubTokens() {
        when(jwtService.generateAccessToken(any())).thenReturn("access");
        when(jwtService.generateRefreshToken(any())).thenReturn("refresh");
        when(jwtService.accessTtlSeconds()).thenReturn(900L);
    }

    @Test
    @DisplayName("Регистрация: логин приводится к нижнему регистру, пароль хешируется, роль CUSTOMER")
    void registerCreatesCustomerWithHashedPassword() {
        when(userRepository.existsByLogin("ivan_99")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        stubTokens();

        TokenResponse response = authService.register(new RegisterRequest("Ivan_99", "password123", " Иван ", "Петров"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("ivan_99");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("hash");
        assertThat(captor.getValue().getFirstName()).isEqualTo("Иван");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.CUSTOMER);
        assertThat(response.accessToken()).isEqualTo("access");
        assertThat(response.refreshToken()).isEqualTo("refresh");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.role()).isEqualTo(Role.CUSTOMER);
    }

    @Test
    @DisplayName("Регистрация с занятым логином → LoginAlreadyExistsException, пользователь не сохраняется")
    void registerWithTakenLoginFails() {
        when(userRepository.existsByLogin("ivan")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("IVAN", "password123", "Иван", "Петров")))
                .isInstanceOf(LoginAlreadyExistsException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Вход с верным паролем возвращает токены")
    void loginSucceeds() {
        User user = user(false);
        when(userRepository.findByLogin("ivan")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "hash")).thenReturn(true);
        stubTokens();

        TokenResponse response = authService.login(new LoginRequest("Ivan", "password123"));

        assertThat(response.userId()).isEqualTo(user.getId());
        assertThat(response.expiresInSeconds()).isEqualTo(900L);
    }

    @Test
    @DisplayName("Неверный пароль и неизвестный логин дают одинаковую ошибку (нельзя перебирать логины)")
    void wrongPasswordAndUnknownLoginLookTheSame() {
        when(userRepository.findByLogin("ivan")).thenReturn(Optional.of(user(false)));
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);
        when(userRepository.findByLogin("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ivan", "bad")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Неверный логин или пароль");
        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", "any")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Неверный логин или пароль");
    }

    @Test
    @DisplayName("Заблокированный пользователь не может войти, даже с верным паролем")
    void blockedUserCannotLogin() {
        when(userRepository.findByLogin("ivan")).thenReturn(Optional.of(user(true)));
        when(passwordEncoder.matches("password123", "hash")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ivan", "password123")))
                .isInstanceOf(UserBlockedException.class);
        verify(jwtService, never()).generateAccessToken(any());
    }

    @Test
    @DisplayName("Refresh выдаёт новую пару токенов")
    void refreshIssuesNewTokens() {
        User user = user(false);
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(user.getId().toString());
        when(jwtService.parseRefreshToken("old-refresh")).thenReturn(claims);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        stubTokens();

        assertThat(authService.refresh("old-refresh").accessToken()).isEqualTo("access");
    }

    @Test
    @DisplayName("Refresh заблокированного пользователя запрещён")
    void refreshOfBlockedUserFails() {
        User user = user(true);
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(user.getId().toString());
        when(jwtService.parseRefreshToken("old-refresh")).thenReturn(claims);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.refresh("old-refresh")).isInstanceOf(UserBlockedException.class);
    }

    @Test
    @DisplayName("Профиль несуществующего пользователя → NotFoundException")
    void profileOfUnknownUserFails() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getProfile(id)).isInstanceOf(NotFoundException.class);
    }
}
