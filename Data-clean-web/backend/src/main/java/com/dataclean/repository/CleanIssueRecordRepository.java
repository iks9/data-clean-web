package com.dataclean.repository;

import com.dataclean.entity.CleanIssueRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CleanIssueRecordRepository extends JpaRepository<CleanIssueRecord, Long> {
    List<CleanIssueRecord> findTop500ByFileIdAndOwnerUsernameOrderByCreatedAtDesc(Long fileId, String ownerUsername);
    List<CleanIssueRecord> findByFileIdAndOwnerUsernameOrderByRowIndexAscIdAsc(Long fileId, String ownerUsername);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from CleanIssueRecord r where r.fileId = ?1")
    int deleteByFileId(Long fileId);
}
