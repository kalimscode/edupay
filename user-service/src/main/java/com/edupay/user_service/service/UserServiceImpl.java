package com.edupay.user_service.service;

import com.edupay.user_service.dto.UserResponse;
import com.edupay.user_service.entity.User;
import com.edupay.user_service.entity.UserRole;
import com.edupay.user_service.exception.UserNotFoundException;
import com.edupay.user_service.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserServiceImpl
        implements UserService {

    private final UserRepository userRepository;

    public UserServiceImpl(
            UserRepository userRepository
    ) {
        this.userRepository = userRepository;
    }

    @Override
    public UserResponse getOrCreateCurrentUser(
            String keycloakUserId,
            String username,
            String email,
            String firstName,
            String lastName,
            String role
    ) {

        return userRepository
                .findByKeycloakUserId(keycloakUserId)
                .map(existingUser -> {

                    existingUser.setUsername(username);
                    existingUser.setEmail(email);
                    existingUser.setFirstName(firstName);
                    existingUser.setLastName(lastName);

                    return toResponse(existingUser);
                })
                .orElseGet(() -> {

                    User user = new User();

                    user.setKeycloakUserId(keycloakUserId);
                    user.setUsername(username);
                    user.setEmail(email);
                    user.setFirstName(firstName);
                    user.setLastName(lastName);

                    user.setRole(
                            resolveRole(role)
                    );

                    return toResponse(
                            userRepository.save(user)
                    );
                });
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getByKeycloakUserId(
            String keycloakUserId
    ) {

        User user = userRepository
                .findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() ->
                        new UserNotFoundException(
                                keycloakUserId
                        )
                );

        return toResponse(user);
    }

    private UserRole resolveRole(String role) {

        if (role == null || role.isBlank()) {
            return UserRole.STUDENT;
        }

        return switch (role) {
            case "ADMIN" -> UserRole.ADMIN;
            case "INSTRUCTOR" -> UserRole.INSTRUCTOR;
            case "STUDENT" -> UserRole.STUDENT;
            default -> UserRole.STUDENT;
        };
    }

    private UserResponse toResponse(
            User user
    ) {

        return new UserResponse(
                user.getId(),
                user.getKeycloakUserId(),
                user.getUsername(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getRole(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}