package com.bank.dao;

import java.util.Map;

public interface SystemSettingsDao {

    Map<String, String> loadAll();

    void saveAll(Map<String, String> settings, Long updatedByUserId);

    void seedDefaultsIfAbsent(Map<String, String> defaults);
}
