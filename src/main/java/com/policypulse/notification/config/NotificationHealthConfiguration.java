package com.policypulse.notification.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.mail.health.MailHealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSenderImpl;

@Configuration(proxyBeanMethods = false)
public class NotificationHealthConfiguration {
    @Bean(name = "mailHealthContributor")
    public HealthIndicator selectedMailProviderHealth(
            ObjectProvider<JavaMailSenderImpl> sender,
            @Value("${notification.provider.mode:disabled}") String mode) {
        if (!"smtp".equals(mode)) {
            return () -> Health.up().withDetail("smtpEnabled", false).build();
        }
        JavaMailSenderImpl smtp = sender.getIfAvailable();
        return smtp == null
                ? () -> Health.down().withDetail("reason", "SMTP sender is not configured").build()
                : new MailHealthIndicator(smtp);
    }
}
