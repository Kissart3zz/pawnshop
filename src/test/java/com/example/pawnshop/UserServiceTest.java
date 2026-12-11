package com.example.pawnshop;

import com.example.pawnshop.model.Role;
import com.example.pawnshop.model.User;
import com.example.pawnshop.repository.UserRepository;
import com.example.pawnshop.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void registerSavesUserWithEncodedPassword() {
        when(passwordEncoder.encode("secret123"))
                .thenReturn("encoded-password");

        userService.register(" student ", "secret123");

        ArgumentCaptor<User> captor =
                ArgumentCaptor.forClass(User.class);

        verify(userRepository).saveAndFlush(captor.capture());

        User savedUser = captor.getValue();

        assertEquals("student", savedUser.getUsername());
        assertEquals("encoded-password", savedUser.getPassword());
        assertEquals(Role.USER, savedUser.getRole());
    }

    @Test
    void registerRejectsShortPassword() {
        assertThrows(
                IllegalArgumentException.class,
                () -> userService.register("student", "123")
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsExistingUsername() {
        when(userRepository.existsByUsername("student"))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.register("student", "secret123")
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void registerRejectsAdminUsername() {
        assertThrows(
                IllegalArgumentException.class,
                () -> userService.register("admin", "secret123")
        );

        verify(userRepository, never()).saveAndFlush(any(User.class));
    }

    @Test
    void changeRoleUpdatesUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("student");
        user.setRole(Role.USER);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        userService.changeRole(1L, Role.EMPLOYEE);

        assertEquals(Role.EMPLOYEE, user.getRole());
        verify(userRepository).save(user);
    }

    @Test
    void changeRoleCannotDemoteMainAdmin() {
        User admin = new User();
        admin.setId(1L);
        admin.setUsername("admin");
        admin.setRole(Role.ADMIN);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(admin));

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.changeRole(1L, Role.USER)
        );

        assertEquals(Role.ADMIN, admin.getRole());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void findByIdRejectsMissingUser() {
        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userService.findById(99L)
        );
    }
}