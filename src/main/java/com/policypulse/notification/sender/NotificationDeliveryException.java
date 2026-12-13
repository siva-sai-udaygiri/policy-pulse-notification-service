package com.policypulse.notification.sender;

public class NotificationDeliveryException extends RuntimeException {
    private final boolean retryable;
    public NotificationDeliveryException(String safeReason, boolean retryable) {
        super(safeReason);
        this.retryable = retryable;
    }
    public boolean isRetryable() { return retryable; }
}
