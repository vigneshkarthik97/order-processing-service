package com.peerislands.orderservice.exception;

/**
 * Thrown when a requested state transition is not permitted by business rules.
 * Maps to HTTP 409 Conflict in the global exception handler.
 */
public class InvalidOrderStateException extends RuntimeException {

    public InvalidOrderStateException(String message) {
        super(message);
    }
}
