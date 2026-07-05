package com.dataclean.repository;

import com.dataclean.entity.AnalysisSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnalysisSnapshotRepository extends JpaRepository<AnalysisSnapshot, Long> {
    List<AnalysisSnapshot> findTop20ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(Long fileId, String ownerUsername);
    void deleteByFileId(Long fileId);
}
