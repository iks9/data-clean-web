package com.dataclean.repository;

import com.dataclean.entity.DataFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DataFileRepository extends JpaRepository<DataFile, Long> {
    List<DataFile> findTop6ByOrderByUploadTimeDesc();
    Optional<DataFile> findFirstByFileHashAndFileSize(String fileHash, Long fileSize);
}
