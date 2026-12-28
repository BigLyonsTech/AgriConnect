package com.agriconnect.common.exception;

/** The request is valid but clashes with existing data. Mapped to 409. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
