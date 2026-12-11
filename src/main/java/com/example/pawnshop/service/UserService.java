package com.example.pawnshop.service;

import com.example.pawnshop.model.Role;
import com.example.pawnshop.model.User;
import com.example.pawnshop.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void register(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Введите логин");
        }

        username = username.strip();

        if (username.length() > 50) {
            throw new IllegalArgumentException(
                    "Логин не должен превышать 50 символов");
        }

        if (password == null
                || password.isBlank()
                || password.length() < 6) {
            throw new IllegalArgumentException(
                    "Пароль должен содержать минимум 6 символов "
                            + "и не может состоять только из пробелов");
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "Слишком длинный пароль");
        }

        if (username.equalsIgnoreCase("admin")
                || userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException(
                    "Этот логин уже занят");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setRole(Role.USER);

        userRepository.saveAndFlush(user);
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    public User findById(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(
                    "Некорректный номер пользователя");
        }

        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Пользователь не найден"));
    }

    @Transactional
    public void changeRole(Long id, Role role) {
        if (role == null) {
            throw new IllegalArgumentException(
                    "Выберите роль пользователя");
        }

        User user = findById(id);

        if ("admin".equals(user.getUsername())
                && role != Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Нельзя изменить роль главного администратора");
        }

        user.setRole(role);
        userRepository.save(user);
    }

    public long count() {
        return userRepository.count();
    }
}