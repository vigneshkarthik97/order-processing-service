package com.peerislands.orderservice.dto.response;

import com.peerislands.orderservice.entity.OrderStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Read-only view of an Order returned to clients.
 * JPA entities are never exposed directly; this class acts as the API contract.
 */
@Getter
@Builder
public class OrderResponse {

    private UUID id;
    private String customerId;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<OrderItemResponse> items;
}
