package com.bank.dao;

import com.bank.model.BiometricEnrollment;
import com.bank.model.BiometricStatus;

import java.util.Optional;

public interface BiometricEnrollmentDao {

    Optional<BiometricEnrollment> findByUserId(long userId);

    BiometricEnrollment upsert(BiometricEnrollment enrollment);

    void updateStatus(long userId, BiometricStatus status);
}
