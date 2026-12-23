package com.lovable.builder.user.repository;

import com.lovable.builder.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsernameIgnoreCase(String username);

    Optional<User> findByUsernameIgnoreCaseAndDeletedAtIsNull(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByIdAndDeletedAtIsNull(Long id);

    Optional<User> findByIdAndDeletedAtIsNull(Long id);
}
