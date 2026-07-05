package com.dataclean.repository;

import com.dataclean.entity.DataFileVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DataFileVersionRepository extends JpaRepository<DataFileVersion, Long> {
    List<DataFileVersion> findByFileIdAndOwnerUsernameOrderByVersionNoDesc(Long fileId, String ownerUsername);
    Optional<DataFileVersion> findByIdAndFileIdAndOwnerUsername(Long id, Long fileId, String ownerUsername);
    long countByFileIdAndOwnerUsername(Long fileId, String ownerUsername);
    void deleteByFileId(Long fileId);
}
