package com.dataclean.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analysis_snapshot")
public class AnalysisSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long fileId;
    private String ownerUsername;
    private String dimensionField;
    private String measureField;
    private String aggregateType;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String labelsJson;
    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String valuesJson;
    private Integer totalGroups;
    private Integer displayGroups;
    private Boolean numericMeasure;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public String getOwnerUsername() { return ownerUsername; }
    public void setOwnerUsername(String ownerUsername) { this.ownerUsername = ownerUsername; }
    public String getDimensionField() { return dimensionField; }
    public void setDimensionField(String dimensionField) { this.dimensionField = dimensionField; }
    public String getMeasureField() { return measureField; }
    public void setMeasureField(String measureField) { this.measureField = measureField; }
    public String getAggregateType() { return aggregateType; }
    public void setAggregateType(String aggregateType) { this.aggregateType = aggregateType; }
    public String getLabelsJson() { return labelsJson; }
    public void setLabelsJson(String labelsJson) { this.labelsJson = labelsJson; }
    public String getValuesJson() { return valuesJson; }
    public void setValuesJson(String valuesJson) { this.valuesJson = valuesJson; }
    public Integer getTotalGroups() { return totalGroups; }
    public void setTotalGroups(Integer totalGroups) { this.totalGroups = totalGroups; }
    public Integer getDisplayGroups() { return displayGroups; }
    public void setDisplayGroups(Integer displayGroups) { this.displayGroups = displayGroups; }
    public Boolean getNumericMeasure() { return numericMeasure; }
    public void setNumericMeasure(Boolean numericMeasure) { this.numericMeasure = numericMeasure; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
