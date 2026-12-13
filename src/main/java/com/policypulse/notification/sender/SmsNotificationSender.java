package com.policypulse.notification.sender;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;
import org.springframework.stereotype.Component;

@Component
public class SmsNotificationSender implements NotificationSender {
    private final ProviderGateway gateway;
    public SmsNotificationSender(ProviderGateway gateway) { this.gateway = gateway; }
    public NotificationChannel channel() { return NotificationChannel.SMS; }
    public String send(Notification notification) { return gateway.send(notification); }
}
