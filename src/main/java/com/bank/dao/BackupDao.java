package com.bank.dao;

import com.bank.model.BackupRecord;

import java.util.List;

public interface BackupDao {

    BackupRecord create(BackupRecord record);

    List<BackupRecord> findAll();
}
