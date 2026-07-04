package com.dataclean.entity;

import javax.persistence.*;

@Entity
public class DataRow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long fileId;
    private Integer rowIndex;

    @Lob
    @Column(columnDefinition = "LONGTEXT")
    private String rowJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getFileId() { return fileId; }
    public void setFileId(Long fileId) { this.fileId = fileId; }
    public Integer getRowIndex() { return rowIndex; }
    public void setRowIndex(Integer rowIndex) { this.rowIndex = rowIndex; }
    public String getRowJson() { return rowJson; }
    public void setRowJson(String rowJson) { this.rowJson = rowJson; }
}
