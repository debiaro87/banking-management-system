package com.bank.model;

import java.time.LocalDateTime;

/**
 * Software simulation enrollment record for BMS SecureID.
 * Stores only a BCrypt-hashed simulation token, never real biometric templates or raw images.
 */
public class BiometricEnrollment {

    private long id;
    private long userId;
    private String templateTokenHash;
    private String enrolledLabel;
    private BiometricStatus status;
    private LocalDateTime enrolledAt;
    private LocalDateTime updatedAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUserId() { return userId; }
    public void setUserId(long userId) { this.userId = userId; }

    public String getTemplateTokenHash() { return templateTokenHash; }
    public void setTemplateTokenHash(String templateTokenHash) { this.templateTokenHash = templateTokenHash; }

    public String getEnrolledLabel() { return enrolledLabel; }
    public void setEnrolledLabel(String enrolledLabel) { this.enrolledLabel = enrolledLabel; }

    public BiometricStatus getStatus() { return status; }
    public void setStatus(BiometricStatus status) { this.status = status; }

    public LocalDateTime getEnrolledAt() { return enrolledAt; }
    public void setEnrolledAt(LocalDateTime enrolledAt) { this.enrolledAt = enrolledAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
