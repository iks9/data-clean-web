package com.dataclean.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "clean_issue_record")
public class CleanIssueRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long fileId;
    private String ownerUsername;
    private Integer rowIndex;
    private String issueType;
    private String fieldName;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String originalValue;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String cleanedValue;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String rowJson;
    private String detail;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
    public Integer getRowIndex() { return rowIndex; }
    public void setRowIndex(Integer rowIndex) { this.rowIndex = rowIndex; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getOriginalValue() { return originalValue; }
    public void setOriginalValue(String originalValue) { this.originalValue = originalValue; }
    public String getCleanedValue() { return cleanedValue; }
    public void setCleanedValue(String cleanedValue) { this.cleanedValue = cleanedValue; }
    public String getRowJson() { return rowJson; }
    public void setRowJson(String rowJson) { this.rowJson = rowJson; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
