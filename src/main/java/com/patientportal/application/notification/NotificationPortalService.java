package com.patientportal.application.notification;

import com.patientportal.application.identity.AuthenticatedUser;
import com.patientportal.application.patient.exception.PatientAccessDeniedException;
import com.patientportal.domain.identity.model.AccountHolderType;
import com.patientportal.domain.identity.model.UserRole;
import com.patientportal.domain.notification.model.ReminderSettings;
import com.patientportal.domain.notification.repository.NotificationRepository;
import com.patientportal.domain.notification.repository.NotificationRepository.FeedPage;
import com.patientportal.domain.notification.repository.ReminderSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class NotificationPortalService {
    private final NotificationRepository notifications;
    private final ReminderSettingsRepository settings;

    public NotificationPortalService(NotificationRepository notifications, ReminderSettingsRepository settings) {
        this.notifications = notifications;
        this.settings = settings;
    }

    public FeedPage listOwn(AuthenticatedUser user, int page, int size) {
        requireRole(user, AccountHolderType.PATIENT, UserRole.PATIENT);
        return notifications.findByPatientId(user.holderId(), page, size);
    }

    public Optional<ReminderSettings> getSetting(AuthenticatedUser user) {
        requireRole(user, AccountHolderType.STAFF, UserRole.ADMIN);
        return settings.find();
    }

    @Transactional
    public ReminderSettings updateSetting(AuthenticatedUser user, int daysBefore) {
        requireRole(user, AccountHolderType.STAFF, UserRole.ADMIN);
        var value = new ReminderSettings(daysBefore);
        settings.save(value);
        return value;
    }

    private static void requireRole(AuthenticatedUser user, AccountHolderType type, UserRole role) {
        if (user == null || user.holderType() != type || !user.hasRole(role)) {
            throw new PatientAccessDeniedException("Notification access denied");
        }
    }
}
