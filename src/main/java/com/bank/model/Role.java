package com.bank.model;

public enum Role {
    ADMIN("Administrator"),
    CUSTOMER("Customer"),
    TELLER("Bank Teller"),
    MANAGER("Bank Manager");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
