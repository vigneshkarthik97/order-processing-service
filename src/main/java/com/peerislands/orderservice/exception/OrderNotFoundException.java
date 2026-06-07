package com.peerislands.orderservice.exception;

import java.util.UUID;

/**
 * Thrown when an order lookup by ID returns no result.
 * Maps to HTTP 404 in the global exception handler.
 */
public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID orderId) {
        super("Order not found with id: " + orderId);
    }
}
