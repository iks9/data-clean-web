package com.dataclean.repository;

import com.dataclean.entity.CleanIssueRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CleanIssueRecordRepository extends JpaRepository<CleanIssueRecord, Long> {
    List<CleanIssueRecord> findTop500ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(Long fileId, String ownerUsername);
    List<CleanIssueRecord> findByFileIdAndOwnerUsernameOrderByRowIndexAscIdAsc(Long fileId, String ownerUsername);
    void deleteByFileId(Long fileId);
}
