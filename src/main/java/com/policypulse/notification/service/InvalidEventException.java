package com.policypulse.notification.service;

/** A permanent event contract error; retrying the same bytes cannot repair it. */
public class InvalidEventException extends RuntimeException {
    public InvalidEventException(String message) { super(message); }
}
