package com.bank.model;

import java.time.LocalDateTime;

public class BackupRecord {

    private long id;
    private String fileName;
    private String filePath;
    private BackupType backupType;
    private BackupStatus status;
    private String checksum;
    private String details;
    private long performedBy;
    private String performedByUsername;
    private LocalDateTime createdAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public BackupType getBackupType() { return backupType; }
    public void setBackupType(BackupType backupType) { this.backupType = backupType; }

    public BackupStatus getStatus() { return status; }
    public void setStatus(BackupStatus status) { this.status = status; }

    public String getChecksum() { return checksum; }
    public void setChecksum(String checksum) { this.checksum = checksum; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public long getPerformedBy() { return performedBy; }
    public void setPerformedBy(long performedBy) { this.performedBy = performedBy; }

    public String getPerformedByUsername() { return performedByUsername; }
    public void setPerformedByUsername(String performedByUsername) { this.performedByUsername = performedByUsername; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
