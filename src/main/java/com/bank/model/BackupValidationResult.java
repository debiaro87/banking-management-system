package com.bank.model;

import java.util.Map;

/**
 * Validation metadata returned before restoring a database backup file.
 */
public class BackupValidationResult {

    private final boolean valid;
    private final String fileName;
    private final String createdAtText;
    private final String checksum;
    private final Map<String, Integer> tableRowCounts;
    private final String summaryMessage;

    public BackupValidationResult(boolean valid, String fileName, String createdAtText,
                                  String checksum, Map<String, Integer> tableRowCounts, String summaryMessage) {
        this.valid = valid;
        this.fileName = fileName;
        this.createdAtText = createdAtText;
        this.checksum = checksum;
        this.tableRowCounts = tableRowCounts;
        this.summaryMessage = summaryMessage;
    }

    public boolean isValid() { return valid; }
    public String getFileName() { return fileName; }
    public String getCreatedAtText() { return createdAtText; }
    public String getChecksum() { return checksum; }
    public Map<String, Integer> getTableRowCounts() { return tableRowCounts; }
    public String getSummaryMessage() { return summaryMessage; }
}
