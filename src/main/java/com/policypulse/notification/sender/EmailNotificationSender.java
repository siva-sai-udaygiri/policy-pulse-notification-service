package com.policypulse.notification.sender;

import com.policypulse.notification.domain.Notification;
import com.policypulse.notification.domain.NotificationChannel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationSender implements NotificationSender {
    private final ObjectProvider<JavaMailSender> mailSender;
    private final ProviderGateway gateway;
    private final String mode;
    private final String from;
    public EmailNotificationSender(ObjectProvider<JavaMailSender> mailSender, ProviderGateway gateway,
            @Value("${notification.provider.mode:disabled}") String mode,
            @Value("${notification.email.from:}") String from) {
        this.mailSender = mailSender;
        this.gateway = gateway;
        this.mode = mode;
        this.from = from;
    }
    public NotificationChannel channel() { return NotificationChannel.EMAIL; }
    public String send(Notification notification) {
        if (!"smtp".equals(mode)) return gateway.send(notification);
        if (from.isBlank() || mailSender.getIfAvailable() == null) {
            throw new NotificationDeliveryException("SMTP sender is not configured", false);
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(notification.getDestination());
        message.setSubject(notification.getSubject());
        message.setText(notification.getMessage());
        try { mailSender.getObject().send(message); }
        catch (MailAuthenticationException | MailParseException e) {
            throw new NotificationDeliveryException("SMTP authentication or message rejected", false);
        } catch (RuntimeException e) {
            throw new NotificationDeliveryException("SMTP delivery failed", true);
        }
        // SMTP has no durable idempotency contract. Prefer the HTTP gateway when duplicates are unacceptable.
        return null;
    }
}