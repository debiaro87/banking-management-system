package com.bank.model;

import java.time.LocalDateTime;

/** One row of the users table. Use id 0 and createdAt null for a user not saved yet. */
public record User(long id, String username, String email, String passwordHash,
                   Role role, LocalDateTime createdAt) {

    /** Leaves out the password hash so it cannot appear in a log. */
    @Override
    public String toString() {
        return "User[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}
