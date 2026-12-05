package ru.newfastpizza.auth.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.newfastpizza.auth.exception.LoginAlreadyExistsException;
import ru.newfastpizza.auth.mapper.UserMapper;
import ru.newfastpizza.auth.model.User;
import ru.newfastpizza.auth.repository.UserRepository;
import ru.newfastpizza.common.contract.InternalCreateUserRequest;
import ru.newfastpizza.common.contract.InternalUserResponse;
import ru.newfastpizza.common.exception.NotFoundException;
import ru.newfastpizza.common.security.Role;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserAdminServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserAdminService service;

    @Test
    @DisplayName("Создание водителя: сохраняется готовый BCrypt-хеш и роль DRIVER")
    void createStoresGivenHashAndRole() {
        InternalCreateUserRequest request = new InternalCreateUserRequest("Driver1", "bcrypt-hash", "Пётр", "Сидоров", Role.DRIVER);
        when(userRepository.existsByLogin("driver1")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userMapper.toInternalResponse(any(User.class)))
                .thenReturn(new InternalUserResponse(UUID.randomUUID(), "driver1", Role.DRIVER, false));

        InternalUserResponse response = service.create(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("driver1");
        assertThat(captor.getValue().getPasswordHash()).isEqualTo("bcrypt-hash");
        assertThat(captor.getValue().getRole()).isEqualTo(Role.DRIVER);
        assertThat(response.role()).isEqualTo(Role.DRIVER);
    }

    @Test
    @DisplayName("Создание с занятым логином → LoginAlreadyExistsException")
    void createWithTakenLoginFails() {
        when(userRepository.existsByLogin("driver1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new InternalCreateUserRequest("driver1", "h", "П", "С", Role.DRIVER)))
                .isInstanceOf(LoginAlreadyExistsException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Блокировка выставляет флаг у существующего пользователя")
    void setBlockedUpdatesFlag() {
        User user = new User();
        user.setId(UUID.randomUUID());
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userMapper.toInternalResponse(user)).thenReturn(new InternalUserResponse(user.getId(), "x", Role.DRIVER, true));

        InternalUserResponse response = service.setBlocked(user.getId(), true);

        assertThat(user.isBlocked()).isTrue();
        assertThat(response.blocked()).isTrue();
    }

    @Test
    @DisplayName("Блокировка несуществующего пользователя → NotFoundException")
    void setBlockedUnknownUserFails() {
        UUID id = UUID.randomUUID();
        when(userRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setBlocked(id, true)).isInstanceOf(NotFoundException.class);
    }
}
