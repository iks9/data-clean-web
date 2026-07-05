package com.dataclean.dto;

public class TaskDownloadFile {
    private final byte[] bytes;
    private final String fileName;
    private final String contentType;

    public TaskDownloadFile(byte[] bytes, String fileName, String contentType) {
        this.bytes = bytes;
        this.fileName = fileName;
        this.contentType = contentType;
    }

    public byte[] getBytes() { return bytes; }
    public String getFileName() { return fileName; }
    public String getContentType() { return contentType; }
}
