package com.policypulse.notification.client.customer;

public record CustomerNotificationProfile(
        Long customerId,
        String email,
        String phoneNumber,
        Boolean emailNotifications,
        Boolean smsNotifications
) {
}