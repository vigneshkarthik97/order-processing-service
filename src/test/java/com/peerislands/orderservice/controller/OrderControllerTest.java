package com.peerislands.orderservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.OrderItemRequest;
import com.peerislands.orderservice.dto.request.UpdateStatusRequest;
import com.peerislands.orderservice.dto.response.OrderItemResponse;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.OrderStatus;
import com.peerislands.orderservice.exception.GlobalExceptionHandler;
import com.peerislands.orderservice.exception.InvalidOrderStateException;
import com.peerislands.orderservice.exception.OrderNotFoundException;
import com.peerislands.orderservice.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("OrderController WebMvc Slice Tests")
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrderService orderService;

    private UUID orderId;
    private OrderResponse sampleResponse;

    @BeforeEach
    void setUp() {
        orderId = UUID.randomUUID();

        sampleResponse = OrderResponse.builder()
                .id(orderId)
                .customerId("cust-123")
                .status(OrderStatus.PENDING)
                .totalAmount(new BigDecimal("20.00"))
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .items(List.of(OrderItemResponse.builder()
                        .id(UUID.randomUUID())
                        .productName("Widget")
                        .quantity(2)
                        .unitPrice(new BigDecimal("10.00"))
                        .subtotal(new BigDecimal("20.00"))
                        .build()))
                .build();
    }

    // ------------------------------------------------------------------ //
    //  POST /api/v1/orders                                                 //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("POST /orders: valid request returns 201 with body")
    void createOrder_validRequest_returns201() throws Exception {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .customerId("cust-123")
                .items(List.of(OrderItemRequest.builder()
                        .productName("Widget")
                        .quantity(2)
                        .unitPrice(new BigDecimal("10.00"))
                        .build()))
                .build();

        when(orderService.createOrder(any())).thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(orderId.toString()))
                .andExpect(jsonPath("$.customerId").value("cust-123"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(20.00));
    }

    @Test
    @DisplayName("POST /orders: missing customerId returns 400")
    void createOrder_missingCustomerId_returns400() throws Exception {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .items(List.of(OrderItemRequest.builder()
                        .productName("Widget").quantity(1).unitPrice(new BigDecimal("5.00")).build()))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /orders: empty items list returns 400")
    void createOrder_emptyItems_returns400() throws Exception {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .customerId("cust-123")
                .items(List.of())
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /orders: negative quantity in item returns 400")
    void createOrder_negativeQuantity_returns400() throws Exception {
        CreateOrderRequest request = CreateOrderRequest.builder()
                .customerId("cust-123")
                .items(List.of(OrderItemRequest.builder()
                        .productName("Widget").quantity(-1).unitPrice(new BigDecimal("5.00")).build()))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ //
    //  GET /api/v1/orders/{id}                                             //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("GET /orders/{id}: existing order returns 200")
    void getOrder_exists_returns200() throws Exception {
        when(orderService.getOrderById(orderId)).thenReturn(sampleResponse);

        mockMvc.perform(get("/api/v1/orders/{id}", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId.toString()))
                .andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    @DisplayName("GET /orders/{id}: unknown id returns 404")
    void getOrder_notFound_returns404() throws Exception {
        when(orderService.getOrderById(orderId)).thenThrow(new OrderNotFoundException(orderId));

        mockMvc.perform(get("/api/v1/orders/{id}", orderId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ------------------------------------------------------------------ //
    //  GET /api/v1/orders                                                  //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("GET /orders: returns paginated list")
    void listOrders_returnsPaginatedList() throws Exception {
        when(orderService.listOrders(eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(sampleResponse), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /orders?status=PENDING: filters by status")
    void listOrders_withStatusFilter_returnsFiltered() throws Exception {
        when(orderService.listOrders(eq(OrderStatus.PENDING), any()))
                .thenReturn(new PageImpl<>(List.of(sampleResponse), PageRequest.of(0, 20), 1));

        mockMvc.perform(get("/api/v1/orders").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("PENDING"));
    }

    @Test
    @DisplayName("GET /orders?status=INVALID: invalid enum returns 400")
    void listOrders_invalidStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/orders").param("status", "INVALID_STATUS"))
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------------ //
    //  PATCH /api/v1/orders/{id}/status                                   //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("PATCH /orders/{id}/status: valid transition returns 200")
    void updateStatus_validTransition_returns200() throws Exception {
        OrderResponse updated = OrderResponse.builder()
                .id(orderId)
                .customerId("cust-123")
                .status(OrderStatus.PROCESSING)
                .totalAmount(new BigDecimal("20.00"))
                .items(List.of())
                .build();

        when(orderService.updateStatus(eq(orderId), any())).thenReturn(updated);

        mockMvc.perform(patch("/api/v1/orders/{id}/status", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateStatusRequest(OrderStatus.PROCESSING))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    @Test
    @DisplayName("PATCH /orders/{id}/status: illegal transition returns 409")
    void updateStatus_illegalTransition_returns409() throws Exception {
        when(orderService.updateStatus(eq(orderId), any()))
                .thenThrow(new InvalidOrderStateException("Cannot transition"));

        mockMvc.perform(patch("/api/v1/orders/{id}/status", orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateStatusRequest(OrderStatus.PENDING))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ------------------------------------------------------------------ //
    //  POST /api/v1/orders/{id}/cancel                                    //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("POST /orders/{id}/cancel: pending order returns 200 CANCELLED")
    void cancelOrder_pending_returns200() throws Exception {
        OrderResponse cancelled = OrderResponse.builder()
                .id(orderId)
                .customerId("cust-123")
                .status(OrderStatus.CANCELLED)
                .totalAmount(new BigDecimal("20.00"))
                .items(List.of())
                .build();

        when(orderService.cancelOrder(orderId)).thenReturn(cancelled);

        mockMvc.perform(post("/api/v1/orders/{id}/cancel", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /orders/{id}/cancel: non-pending order returns 409")
    void cancelOrder_nonPending_returns409() throws Exception {
        when(orderService.cancelOrder(orderId))
                .thenThrow(new InvalidOrderStateException("Cannot cancel from SHIPPED"));

        mockMvc.perform(post("/api/v1/orders/{id}/cancel", orderId))
                .andExpect(status().isConflict());
    }
}
