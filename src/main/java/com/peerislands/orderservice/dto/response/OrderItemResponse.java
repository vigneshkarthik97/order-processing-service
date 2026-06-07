package com.peerislands.orderservice.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only view of a single order line item.
 */
@Getter
@Builder
public class OrderItemResponse {

    private UUID id;
    private String productName;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal subtotal;
}
