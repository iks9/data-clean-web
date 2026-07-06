package com.dataclean.repository;

import com.dataclean.entity.TaskRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TaskRecordRepository extends JpaRepository<TaskRecord, Long> {
    List<TaskRecord> findTop100ByOwnerUsernameOrderByCreatedAtDesc(String ownerUsername);
    Optional<TaskRecord> findByIdAndOwnerUsername(Long id, String ownerUsername);
    List<TaskRecord> findByStatusAndFinishedAtBeforeAndResultFilePathIsNotNull(String status, LocalDateTime finishedAt);
}
