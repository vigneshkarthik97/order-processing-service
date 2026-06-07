package com.peerislands.orderservice.entity;

/**
 * Lifecycle states an Order can occupy.
 * Valid forward transitions: PENDING → PROCESSING → SHIPPED → DELIVERED
 * CANCELLED is a terminal state reachable only from PENDING.
 */
public enum OrderStatus {
    PENDING,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELLED
}
