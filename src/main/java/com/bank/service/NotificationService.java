package com.bank.service;

import com.bank.dao.AuditLogDao;
import com.bank.dao.JdbcAuditLogDao;
import com.bank.dao.JdbcNotificationDao;
import com.bank.dao.JdbcUserDao;
import com.bank.dao.NotificationDao;
import com.bank.dao.UserDao;
import com.bank.model.AuditLog;
import com.bank.model.Notification;
import com.bank.model.Role;
import com.bank.model.User;
import com.bank.model.UserStatus;
import com.bank.util.AuthorizationException;
import com.bank.util.BusinessException;
import com.bank.util.SessionManager;
import com.bank.util.ValidationUtil;

import java.util.List;

/**
 * Persistent Notification Center service with strict per-user ownership isolation.
 */
public class NotificationService {

    private final NotificationDao notificationDao;
    private final UserDao userDao;
    private final AuditLogDao auditLogDao;

    public NotificationService() {
        this(new JdbcNotificationDao(), new JdbcUserDao(), new JdbcAuditLogDao());
    }

    public NotificationService(NotificationDao notificationDao, UserDao userDao, AuditLogDao auditLogDao) {
        this.notificationDao = notificationDao;
        this.userDao = userDao;
        this.auditLogDao = auditLogDao;
    }

    /**
     * Internal system helper used after a transaction or account status change commits.
     */
    public void notifyUser(long userId, String title, String message, String category,
                           String relatedEntityType, Long relatedEntityId) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setTitle(title);
        n.setMessage(message);
        n.setCategory(category);
        n.setRead(false);
        n.setRelatedEntityType(relatedEntityType);
        n.setRelatedEntityId(relatedEntityId);
        notificationDao.create(n);
    }

    /**
     * Allows an Administrator to send an announcement to all active users or a specific role.
     */
    public int sendAnnouncement(Role targetRole, String title, String message) {
        User actor = SessionManager.requireRole(Role.ADMIN);
        String cleanTitle = ValidationUtil.requireNonBlank(title, "Announcement title");
        String cleanMsg = ValidationUtil.requireNonBlank(message, "Announcement message");

        List<User> recipients = userDao.search(null, targetRole, UserStatus.ACTIVE);
        for (User recipient : recipients) {
            notifyUser(recipient.getId(), cleanTitle, cleanMsg, "ANNOUNCEMENT", "USER", recipient.getId());
        }
        auditLogDao.create(new AuditLog(actor.getId(), "ANNOUNCEMENT_SENT", "NOTIFICATION", null,
                "Sent announcement '" + cleanTitle + "' to " + recipients.size() + " user(s)"));
        return recipients.size();
    }

    public List<Notification> getOwnNotifications(boolean unreadOnly) {
        User actor = SessionManager.requireAuthenticatedUser();
        return notificationDao.findByUserId(actor.getId(), unreadOnly);
    }

    public long getOwnUnreadCount() {
        User actor = SessionManager.requireAuthenticatedUser();
        return notificationDao.countUnreadByUserId(actor.getId());
    }

    public void markAsRead(long notificationId) {
        User actor = SessionManager.requireAuthenticatedUser();
        Notification notification = notificationDao.findById(notificationId)
                .orElseThrow(() -> new BusinessException("Notification not found."));
        if (notification.getUserId() != actor.getId()) {
            throw new AuthorizationException("Access denied: cannot modify another user's notification.");
        }
        notificationDao.markAsRead(notificationId, actor.getId());
    }

    public void markAllAsRead() {
        User actor = SessionManager.requireAuthenticatedUser();
        notificationDao.markAllAsRead(actor.getId());
    }
}
