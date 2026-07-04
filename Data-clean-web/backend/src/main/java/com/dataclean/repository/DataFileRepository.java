package com.dataclean.repository;

import com.dataclean.entity.DataFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DataFileRepository extends JpaRepository<DataFile, Long> {
    List<DataFile> findTop6ByOrderByUploadTimeDesc();
    List<DataFile> findByOwnerUsername(String ownerUsername);
    List<DataFile> findByOwnerUsernameAndFileNameContainingIgnoreCase(String ownerUsername, String fileName);
    List<DataFile> findTop6ByOwnerUsernameOrderByUploadTimeDesc(String ownerUsername);
    Optional<DataFile> findFirstByFileHashAndFileSize(String fileHash, Long fileSize);
    Optional<DataFile> findFirstByOwnerUsernameAndFileHashAndFileSize(String ownerUsername, String fileHash, Long fileSize);
}
