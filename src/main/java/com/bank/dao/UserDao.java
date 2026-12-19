package com.bank.dao;

import com.bank.model.Role;
import com.bank.model.User;
import com.bank.model.UserStatus;

import java.util.List;
import java.util.Optional;

public interface UserDao {

    Optional<User> findById(long id);

    Optional<User> findByUsername(String username);

    List<User> findAll();

    List<User> search(String keyword, Role role, UserStatus status);

    User create(User user);

    User create(User user, TransactionContext context);

    void updateRoleAndStatus(long userId, Role role, UserStatus status);

    void updatePasswordHash(long userId, String passwordHash);

    long countAll();

    long countByRole(Role role);
}
