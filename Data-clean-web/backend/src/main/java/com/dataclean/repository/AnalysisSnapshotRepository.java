package com.dataclean.repository;

import com.dataclean.entity.AnalysisSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AnalysisSnapshotRepository extends JpaRepository<AnalysisSnapshot, Long> {
    List<AnalysisSnapshot> findTop20ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(Long fileId, String ownerUsername);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from AnalysisSnapshot s where s.fileId = ?1")
    int deleteByFileId(Long fileId);
}
