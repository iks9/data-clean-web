package com.dataclean.repository;

import com.dataclean.entity.DataRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DataRowRepository extends JpaRepository<DataRow, Long> {
    Page<DataRow> findByFileIdOrderByRowIndexAsc(Long fileId, Pageable pageable);
    List<DataRow> findByFileIdOrderByRowIndexAsc(Long fileId);
    Optional<DataRow> findByFileIdAndRowIndex(Long fileId, Integer rowIndex);
    long countByFileId(Long fileId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from DataRow r where r.fileId = ?1")
    int deleteByFileId(Long fileId);
    @Modifying
    @Query("update DataRow r set r.fileId = ?2 where r.fileId = ?1")
    int updateFileId(Long sourceFileId, Long targetFileId);
}
