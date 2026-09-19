package com.edupay.user_service.repository;

import com.edupay.user_service.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository
        extends JpaRepository<User, Long> {

    Optional<User> findByKeycloakUserId(
            String keycloakUserId
    );

    Optional<User> findByUsername(
            String username
    );

    Optional<User> findByEmail(
            String email
    );
}