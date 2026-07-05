package com.dataclean.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "data_file_version")
public class DataFileVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long fileId;
    private String ownerUsername;
    private Integer versionNo;
    private String actionType;
    private Long rowCount;
    private Integer fieldCount;
    private Integer missingCells;
    private Integer duplicateRows;
    private Integer cleanedRows;
    private String status;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String rowsJson;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
    public Integer getVersionNo() { return versionNo; }
    public void setVersionNo(Integer versionNo) { this.versionNo = versionNo; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public Long getRowCount() { return rowCount; }
    public void setRowCount(Long rowCount) { this.rowCount = rowCount; }
    public Integer getFieldCount() { return fieldCount; }
    public void setFieldCount(Integer fieldCount) { this.fieldCount = fieldCount; }
    public Integer getMissingCells() { return missingCells; }
    public void setMissingCells(Integer missingCells) { this.missingCells = missingCells; }
    public Integer getDuplicateRows() { return duplicateRows; }
    public void setDuplicateRows(Integer duplicateRows) { this.duplicateRows = duplicateRows; }
    public Integer getCleanedRows() { return cleanedRows; }
    public void setCleanedRows(Integer cleanedRows) { this.cleanedRows = cleanedRows; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRowsJson() { return rowsJson; }
    public void setRowsJson(String rowsJson) { this.rowsJson = rowsJson; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
