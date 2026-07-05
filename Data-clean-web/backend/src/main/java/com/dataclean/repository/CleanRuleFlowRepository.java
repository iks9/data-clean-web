package com.dataclean.repository;

import com.dataclean.entity.CleanRuleFlow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CleanRuleFlowRepository extends JpaRepository<CleanRuleFlow, Long> {
    List<CleanRuleFlow> findByOwnerUsernameOrderByUpdatedAtDesc(String ownerUsername);
    Optional<CleanRuleFlow> findByIdAndOwnerUsername(Long id, String ownerUsername);
    Optional<CleanRuleFlow> findFirstByOwnerUsernameAndFlowName(String ownerUsername, String flowName);
}
