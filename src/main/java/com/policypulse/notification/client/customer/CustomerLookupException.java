package com.policypulse.notification.client.customer;

public class CustomerLookupException extends RuntimeException {
    public CustomerLookupException(String message) { super(message); }
    public CustomerLookupException(String message, Throwable cause) { super(message, cause); }
}
