package com.peerislands.orderservice.controller;

import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.UpdateStatusRequest;
import com.peerislands.orderservice.dto.response.ErrorResponse;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.OrderStatus;
import com.peerislands.orderservice.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for the Order domain.
 * All routes are prefixed with /api/v1/orders.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order lifecycle management API")
public class OrderController {

    private final OrderService orderService;

    // ------------------------------------------------------------------ //
    //  Create                                                              //
    // ------------------------------------------------------------------ //

    @Operation(summary = "Create a new order",
               description = "Creates an order in PENDING status. totalAmount is computed server-side from items.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", description = "Validation failure",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        log.info("POST /api/v1/orders customerId={}", request.getCustomerId());
        OrderResponse response = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ------------------------------------------------------------------ //
    //  Read single                                                         //
    // ------------------------------------------------------------------ //

    @Operation(summary = "Get order by ID")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOrder(
            @Parameter(description = "Order UUID") @PathVariable UUID id) {
        log.debug("GET /api/v1/orders/{}", id);
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    // ------------------------------------------------------------------ //
    //  Read list                                                           //
    // ------------------------------------------------------------------ //

    @Operation(summary = "List orders with optional status filter",
               description = "Returns a paginated list. Use ?status=PENDING to filter. Default page=0, size=20.")
    @ApiResponse(responseCode = "200", description = "Paginated order list")
    @GetMapping
    public ResponseEntity<Page<OrderResponse>> listOrders(
            @Parameter(description = "Filter by status")
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.debug("GET /api/v1/orders status={} page={} size={}", status, page, size);
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return ResponseEntity.ok(orderService.listOrders(status, pageable));
    }

    // ------------------------------------------------------------------ //
    //  Update status                                                       //
    // ------------------------------------------------------------------ //

    @Operation(summary = "Update order status",
               description = "Transitions order to a new status. Illegal transitions return 409.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Status updated"),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Illegal state transition",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{id}/status")
    public ResponseEntity<OrderResponse> updateStatus(
            @Parameter(description = "Order UUID") @PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request) {

        log.info("PATCH /api/v1/orders/{}/status -> {}", id, request.getStatus());
        return ResponseEntity.ok(orderService.updateStatus(id, request));
    }

    // ------------------------------------------------------------------ //
    //  Cancel                                                              //
    // ------------------------------------------------------------------ //

    @Operation(summary = "Cancel an order",
               description = "Cancels the order if it is in PENDING status. Returns 409 otherwise.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order cancelled"),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order cannot be cancelled from its current status",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @Parameter(description = "Order UUID") @PathVariable UUID id) {

        log.info("POST /api/v1/orders/{}/cancel", id);
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }
}
