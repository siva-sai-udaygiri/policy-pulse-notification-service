package com.policypulse.notification.sender;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;

public interface NotificationSender {

    NotificationChannel channel();

    String send(Notification notification);
}