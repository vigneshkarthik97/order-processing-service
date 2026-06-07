package com.peerislands.orderservice.mapper;

import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.OrderItemRequest;
import com.peerislands.orderservice.dto.response.OrderItemResponse;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.Order;
import com.peerislands.orderservice.entity.OrderItem;
import com.peerislands.orderservice.entity.OrderStatus;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Converts between JPA entities and DTOs.
 * Keeping mapping logic here (rather than in controllers or services)
 * means each layer stays focused on its own responsibility.
 */
@Component
public class OrderMapper {

    // ------------------------------------------------------------------ //
    //  Entity → Response DTO                                              //
    // ------------------------------------------------------------------ //

    public OrderResponse toResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .customerId(order.getCustomerId())
                .status(order.getStatus())
                .totalAmount(order.getTotalAmount())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .items(toItemResponses(order.getItems()))
                .build();
    }

    public List<OrderItemResponse> toItemResponses(List<OrderItem> items) {
        return items.stream()
                .map(this::toItemResponse)
                .toList();
    }

    public OrderItemResponse toItemResponse(OrderItem item) {
        return OrderItemResponse.builder()
                .id(item.getId())
                .productName(item.getProductName())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .build();
    }

    // ------------------------------------------------------------------ //
    //  Request DTO → Entity                                               //
    // ------------------------------------------------------------------ //

    public Order toEntity(CreateOrderRequest request) {
        Order order = new Order();
        order.setCustomerId(request.getCustomerId());
        order.setStatus(OrderStatus.PENDING);

        request.getItems().stream()
                .map(this::toItemEntity)
                .forEach(order::addItem);

        order.recalculateTotalAmount();
        return order;
    }

    public OrderItem toItemEntity(OrderItemRequest request) {
        return new OrderItem(
                request.getProductName(),
                request.getQuantity(),
                request.getUnitPrice()
        );
    }
}
