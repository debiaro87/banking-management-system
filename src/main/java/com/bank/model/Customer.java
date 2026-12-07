package com.bank.model;

import java.time.LocalDateTime;

/** One row of the customers table. */
public record Customer(long id, long userId, String fullName, String phone,
                       String address, LocalDateTime createdAt) {

    /** The customer ID shown on screen, for example CUS-000007. */
    public String customerCode() {
        return String.format("CUS-%06d", id);
    }
}
