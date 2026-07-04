package com.dataclean.repository;

import com.dataclean.entity.CleanRuleTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CleanRuleTemplateRepository extends JpaRepository<CleanRuleTemplate, Long> {
    List<CleanRuleTemplate> findByOwnerUsernameOrderByUpdatedAtDesc(String ownerUsername);
    Optional<CleanRuleTemplate> findByIdAndOwnerUsername(Long id, String ownerUsername);
    Optional<CleanRuleTemplate> findFirstByOwnerUsernameAndTemplateName(String ownerUsername, String templateName);
}
