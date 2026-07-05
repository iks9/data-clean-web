package com.dataclean.repository;

import com.dataclean.entity.DataRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DataRowRepository extends JpaRepository<DataRow, Long> {
    Page<DataRow> findByFileIdOrderByRowIndexAsc(Long fileId, Pageable pageable);
    List<DataRow> findByFileIdOrderByRowIndexAsc(Long fileId);
    Optional<DataRow> findByFileIdAndRowIndex(Long fileId, Integer rowIndex);
    long countByFileId(Long fileId);
    void deleteByFileId(Long fileId);
}
