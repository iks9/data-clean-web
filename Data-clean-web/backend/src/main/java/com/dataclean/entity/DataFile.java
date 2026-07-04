package com.dataclean.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
public class DataFile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fileName;
    private String fileType;
    private Long fileSize;
    private Long rowCount;
    private Integer fieldCount;
    private String status;
    private String storagePath;
    private String fileHash;
    private String ownerUsername;
    private String businessCategory;
    private String businessSource;
    private String tags;
    private LocalDateTime uploadTime;
    private Integer missingCells;
    private Integer duplicateRows;
    private Integer cleanedRows;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public Long getRowCount() { return rowCount; }
    public void setRowCount(Long rowCount) { this.rowCount = rowCount; }
    public Integer getFieldCount() { return fieldCount; }
    public void setFieldCount(Integer fieldCount) { this.fieldCount = fieldCount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
    public String getFileHash() { return fileHash; }
    public void setFileHash(String fileHash) { this.fileHash = fileHash; }
    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
    public String getBusinessCategory() { return businessCategory; }
    public void setBusinessCategory(String businessCategory) { this.businessCategory = businessCategory; }
    public String getBusinessSource() { return businessSource; }
    public void setBusinessSource(String businessSource) { this.businessSource = businessSource; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    public LocalDateTime getUploadTime() { return uploadTime; }
    public void setUploadTime(LocalDateTime uploadTime) { this.uploadTime = uploadTime; }
    public Integer getMissingCells() { return missingCells; }
    public void setMissingCells(Integer missingCells) { this.missingCells = missingCells; }
    public Integer getDuplicateRows() { return duplicateRows; }
    public void setDuplicateRows(Integer duplicateRows) { this.duplicateRows = duplicateRows; }
    public Integer getCleanedRows() { return cleanedRows; }
    public void setCleanedRows(Integer cleanedRows) { this.cleanedRows = cleanedRows; }
}
