package com.peerislands.orderservice.dto.request;

import com.peerislands.orderservice.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Payload for PATCH /api/v1/orders/{id}/status.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStatusRequest {

    @NotNull(message = "status must not be null")
    private OrderStatus status;
}
