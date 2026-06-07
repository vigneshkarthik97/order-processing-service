package com.peerislands.orderservice.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.OrderItemRequest;
import com.peerislands.orderservice.dto.request.UpdateStatusRequest;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full-stack integration tests using a real Spring context and H2 database.
 * Each test is @Transactional so the DB is rolled back after each test method.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Order Processing Integration Tests")
class OrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    // ------------------------------------------------------------------ //
    //  Helpers                                                             //
    // ------------------------------------------------------------------ //

    private CreateOrderRequest buildValidRequest() {
        return CreateOrderRequest.builder()
                .customerId("integration-customer")
                .items(List.of(
                        OrderItemRequest.builder()
                                .productName("Widget")
                                .quantity(2)
                                .unitPrice(new BigDecimal("10.00"))
                                .build(),
                        OrderItemRequest.builder()
                                .productName("Gadget")
                                .quantity(1)
                                .unitPrice(new BigDecimal("25.00"))
                                .build()))
                .build();
    }

    private OrderResponse createOrderAndExtract() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidRequest())))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readValue(result.getResponse().getContentAsString(), OrderResponse.class);
    }

    // ------------------------------------------------------------------ //
    //  Flow 1: create → fetch → cancel                                    //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("Flow: create → fetch → cancel")
    void createFetchCancelFlow() throws Exception {
        // Step 1: Create
        OrderResponse created = createOrderAndExtract();
        assertThat(created.getId()).isNotNull();
        assertThat(created.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(created.getTotalAmount()).isEqualByComparingTo(new BigDecimal("45.00")); // 2×10 + 1×25

        // Step 2: Fetch
        mockMvc.perform(get("/api/v1/orders/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.getId().toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(45.0));

        // Step 3: Cancel
        mockMvc.perform(post("/api/v1/orders/{id}/cancel", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        // Step 4: Cancel again → 409
        mockMvc.perform(post("/api/v1/orders/{id}/cancel", created.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // ------------------------------------------------------------------ //
    //  Flow 2: create → fetch → status update → fetch                     //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("Flow: create → fetch → PENDING→PROCESSING status update → fetch")
    void createFetchStatusUpdateFetchFlow() throws Exception {
        // Step 1: Create
        OrderResponse created = createOrderAndExtract();
        assertThat(created.getStatus()).isEqualTo(OrderStatus.PENDING);

        // Step 2: Fetch the created order
        mockMvc.perform(get("/api/v1/orders/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        // Step 3: Update status to PROCESSING
        mockMvc.perform(patch("/api/v1/orders/{id}/status", created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateStatusRequest(OrderStatus.PROCESSING))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));

        // Step 4: Fetch again to confirm
        mockMvc.perform(get("/api/v1/orders/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROCESSING"));
    }

    // ------------------------------------------------------------------ //
    //  Validation / error cases                                            //
    // ------------------------------------------------------------------ //

    @Test
    @DisplayName("GET /orders/{randomUUID}: unknown order returns 404")
    void getOrder_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/v1/orders/{id}", java.util.UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("POST /orders: missing customerId returns 400")
    void createOrder_missingCustomerId_returns400() throws Exception {
        CreateOrderRequest bad = CreateOrderRequest.builder()
                .items(List.of(OrderItemRequest.builder()
                        .productName("Widget").quantity(1).unitPrice(new BigDecimal("5.00")).build()))
                .build();

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("GET /orders: paginated list returns content and metadata")
    void listOrders_returnsPaginatedMetadata() throws Exception {
        createOrderAndExtract();

        mockMvc.perform(get("/api/v1/orders").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.pageable").exists());
    }

    @Test
    @DisplayName("GET /orders?status=PENDING: returns only PENDING orders")
    void listOrders_statusFilter_returnsOnlyMatching() throws Exception {
        createOrderAndExtract(); // creates a PENDING order

        mockMvc.perform(get("/api/v1/orders").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("PENDING"));
    }
}
