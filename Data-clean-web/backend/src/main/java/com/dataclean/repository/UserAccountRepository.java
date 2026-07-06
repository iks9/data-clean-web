package com.dataclean.repository;

import com.dataclean.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByApiTokenHash(String apiTokenHash);
    boolean existsByUsername(String username);
    List<UserAccount> findAllByOrderByCreatedAtDesc();
}
