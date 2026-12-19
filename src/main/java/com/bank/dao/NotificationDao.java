package com.bank.dao;

import com.bank.model.Notification;

import java.util.List;
import java.util.Optional;

public interface NotificationDao {

    Notification create(Notification notification);

    Optional<Notification> findById(long id);

    List<Notification> findByUserId(long userId, boolean unreadOnly);

    long countUnreadByUserId(long userId);

    void markAsRead(long notificationId, long userId);

    void markAllAsRead(long userId);
}
