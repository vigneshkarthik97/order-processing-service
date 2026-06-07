package com.peerislands.orderservice.service;

import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.OrderItemRequest;
import com.peerislands.orderservice.dto.request.UpdateStatusRequest;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.Order;
import com.peerislands.orderservice.entity.OrderItem;
import com.peerislands.orderservice.entity.OrderStatus;
import com.peerislands.orderservice.exception.InvalidOrderStateException;
import com.peerislands.orderservice.exception.OrderNotFoundException;
import com.peerislands.orderservice.mapper.OrderMapper;
import com.peerislands.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService Unit Tests")
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderMapper orderMapper;

    @InjectMocks
    private OrderService orderService;

    private UUID orderId;
    private Order pendingOrder;
    private OrderResponse pendingResponse;

    @BeforeEach
    void setUp() {
        orderId = UUID.randomUUID();

        OrderItem item = new OrderItem("Widget", 2, new BigDecimal("10.00"));

        pendingOrder = new Order();
        pendingOrder.setCustomerId("cust-123");
        pendingOrder.setStatus(OrderStatus.PENDING);
        pendingOrder.addItem(item);
        pendingOrder.recalculateTotalAmount();

        pendingResponse = OrderResponse.builder()
                .id(orderId)
                .customerId("cust-123")
                .status(OrderStatus.PENDING)
                .totalAmount(new BigDecimal("20.00"))
                .items(List.of())
                .build();
    }

    // ------------------------------------------------------------------ //
    //  createOrder                                                         //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("createOrder: saves order and returns mapped response")
    void createOrder_successfullySavesAndReturnsResponse() {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .customerId("cust-123")
                .items(List.of(OrderItemRequest.builder()
                        .productName("Widget")
                        .quantity(2)
                        .unitPrice(new BigDecimal("10.00"))
                        .build()))
                .build();

        when(orderMapper.toEntity(request)).thenReturn(pendingOrder);
        when(orderRepository.save(pendingOrder)).thenReturn(pendingOrder);
        when(orderMapper.toResponse(pendingOrder)).thenReturn(pendingResponse);

        OrderResponse result = orderService.createOrder(request);

        assertThat(result).isNotNull();
        assertThat(result.getCustomerId()).isEqualTo("cust-123");
        assertThat(result.getStatus()).isEqualTo(OrderStatus.PENDING);
        verify(orderRepository).save(pendingOrder);
    }

    @Test
    @DisplayName("createOrder: totalAmount computed correctly for multiple items")
    void createOrder_totalAmountIsComputedFromItems() {
        // Build entity with two items: 2×10 + 3×5 = 35
        OrderItem item1 = new OrderItem("Widget", 2, new BigDecimal("10.00"));
        OrderItem item2 = new OrderItem("Gadget", 3, new BigDecimal("5.00"));

        Order order = new Order();
        order.setCustomerId("cust-abc");
        order.setStatus(OrderStatus.PENDING);
        order.addItem(item1);
        order.addItem(item2);
        order.recalculateTotalAmount();

        assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("35.00"));
    }

    // ------------------------------------------------------------------ //
    //  getOrderById                                                        //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("getOrderById: returns response when order exists")
    void getOrderById_returnsResponse() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));
        when(orderMapper.toResponse(pendingOrder)).thenReturn(pendingResponse);

        OrderResponse result = orderService.getOrderById(orderId);

        assertThat(result).isEqualTo(pendingResponse);
    }

    @Test
    @DisplayName("getOrderById: throws OrderNotFoundException when not found")
    void getOrderById_throwsWhenNotFound() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrderById(orderId))
                .isInstanceOf(OrderNotFoundException.class)
                .hasMessageContaining(orderId.toString());
    }

    // ------------------------------------------------------------------ //
    //  cancelOrder                                                         //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("cancelOrder: cancels PENDING order successfully")
    void cancelOrder_pendingOrderIsCancelled() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));
        when(orderRepository.save(any(Order.class))).thenReturn(pendingOrder);
        when(orderMapper.toResponse(any(Order.class))).thenReturn(
                OrderResponse.builder().id(orderId).status(OrderStatus.CANCELLED).items(List.of()).build());

        OrderResponse result = orderService.cancelOrder(orderId);

        assertThat(result.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(pendingOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderRepository).save(pendingOrder);
    }

    @Test
    @DisplayName("cancelOrder: throws when order is not PENDING")
    void cancelOrder_throwsWhenNotPending() {
        pendingOrder.setStatus(OrderStatus.SHIPPED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));

        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessageContaining("SHIPPED");
    }

    @Test
    @DisplayName("cancelOrder: throws when order is already CANCELLED")
    void cancelOrder_throwsWhenAlreadyCancelled() {
        pendingOrder.setStatus(OrderStatus.CANCELLED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));

        assertThatThrownBy(() -> orderService.cancelOrder(orderId))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessageContaining("CANCELLED");
    }

    // ------------------------------------------------------------------ //
    //  updateStatus                                                        //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("updateStatus: valid transition PENDING → PROCESSING succeeds")
    void updateStatus_validTransitionSucceeds() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));
        when(orderRepository.save(any(Order.class))).thenReturn(pendingOrder);
        when(orderMapper.toResponse(any())).thenReturn(
                OrderResponse.builder().id(orderId).status(OrderStatus.PROCESSING).items(List.of()).build());

        OrderResponse result = orderService.updateStatus(orderId,
                new UpdateStatusRequest(OrderStatus.PROCESSING));

        assertThat(result.getStatus()).isEqualTo(OrderStatus.PROCESSING);
        assertThat(pendingOrder.getStatus()).isEqualTo(OrderStatus.PROCESSING);
    }

    @Test
    @DisplayName("updateStatus: illegal transition DELIVERED → PENDING throws")
    void updateStatus_illegalTransitionThrows() {
        pendingOrder.setStatus(OrderStatus.DELIVERED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));

        assertThatThrownBy(() -> orderService.updateStatus(orderId,
                new UpdateStatusRequest(OrderStatus.PENDING)))
                .isInstanceOf(InvalidOrderStateException.class)
                .hasMessageContaining("DELIVERED");
    }

    @Test
    @DisplayName("updateStatus: illegal transition SHIPPED → PENDING throws")
    void updateStatus_shippedToPendingThrows() {
        pendingOrder.setStatus(OrderStatus.SHIPPED);
        when(orderRepository.findById(orderId)).thenReturn(Optional.of(pendingOrder));

        assertThatThrownBy(() -> orderService.updateStatus(orderId,
                new UpdateStatusRequest(OrderStatus.PENDING)))
                .isInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    @DisplayName("updateStatus: throws OrderNotFoundException when order absent")
    void updateStatus_throwsWhenNotFound() {
        when(orderRepository.findById(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.updateStatus(orderId,
                new UpdateStatusRequest(OrderStatus.PROCESSING)))
                .isInstanceOf(OrderNotFoundException.class);
    }
}
