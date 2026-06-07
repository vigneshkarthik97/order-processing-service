package com.peerislands.orderservice.service;

import com.peerislands.orderservice.dto.request.CreateOrderRequest;
import com.peerislands.orderservice.dto.request.UpdateStatusRequest;
import com.peerislands.orderservice.dto.response.OrderResponse;
import com.peerislands.orderservice.entity.Order;
import com.peerislands.orderservice.entity.OrderStatus;
import com.peerislands.orderservice.exception.InvalidOrderStateException;
import com.peerislands.orderservice.exception.OrderNotFoundException;
import com.peerislands.orderservice.mapper.OrderMapper;
import com.peerislands.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Business logic for Order lifecycle management.
 * <p>
 * All public methods are transactional; read-only methods use readOnly=true
 * for slight performance gains and to prevent accidental writes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;

    /**
     * Permitted forward transitions. Each key maps to the set of statuses it
     * may legally transition to. CANCELLED and DELIVERED are terminal states.
     */
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.PENDING,    EnumSet.of(OrderStatus.PROCESSING, OrderStatus.CANCELLED),
            OrderStatus.PROCESSING, EnumSet.of(OrderStatus.SHIPPED),
            OrderStatus.SHIPPED,    EnumSet.of(OrderStatus.DELIVERED),
            OrderStatus.DELIVERED,  EnumSet.noneOf(OrderStatus.class),
            OrderStatus.CANCELLED,  EnumSet.noneOf(OrderStatus.class)
    );

    // ------------------------------------------------------------------ //
    //  Create                                                              //
    // ------------------------------------------------------------------ //

    /**
     * Creates a new order from the request payload.
     * totalAmount is computed server-side; client-supplied totals are ignored.
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Creating order for customerId={}", request.getCustomerId());

        Order order = orderMapper.toEntity(request);
        Order saved = orderRepository.save(order);

        log.info("Order created with id={} totalAmount={}", saved.getId(), saved.getTotalAmount());
        return orderMapper.toResponse(saved);
    }

    // ------------------------------------------------------------------ //
    //  Read                                                                //
    // ------------------------------------------------------------------ //

    /**
     * Fetches a single order by ID or throws {@link OrderNotFoundException}.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(UUID id) {
        log.debug("Fetching order id={}", id);
        Order order = findOrThrow(id);
        return orderMapper.toResponse(order);
    }

    /**
     * Returns a paginated list of orders, optionally filtered by status.
     */
    @Transactional(readOnly = true)
    public Page<OrderResponse> listOrders(OrderStatus status, Pageable pageable) {
        log.debug("Listing orders status={} page={}", status, pageable.getPageNumber());

        Page<Order> page = (status != null)
                ? orderRepository.findByStatus(status, pageable)
                : orderRepository.findAll(pageable);

        return page.map(orderMapper::toResponse);
    }

    // ------------------------------------------------------------------ //
    //  Update status                                                       //
    // ------------------------------------------------------------------ //

    /**
     * Transitions an order to a new status, validating the transition is legal.
     */
    @Transactional
    public OrderResponse updateStatus(UUID id, UpdateStatusRequest request) {
        Order order = findOrThrow(id);
        OrderStatus current = order.getStatus();
        OrderStatus next = request.getStatus();

        validateTransition(current, next);

        log.info("Transitioning order id={} from {} to {}", id, current, next);
        order.setStatus(next);
        return orderMapper.toResponse(orderRepository.save(order));
    }

    // ------------------------------------------------------------------ //
    //  Cancel                                                              //
    // ------------------------------------------------------------------ //

    /**
     * Cancels an order that is currently PENDING.
     * Any other current status produces a 409 Conflict.
     */
    @Transactional
    public OrderResponse cancelOrder(UUID id) {
        Order order = findOrThrow(id);

        if (order.getStatus() != OrderStatus.PENDING) {
            throw new InvalidOrderStateException(
                    "Order " + id + " cannot be cancelled from status " + order.getStatus()
                    + ". Only PENDING orders may be cancelled.");
        }

        log.info("Cancelling order id={}", id);
        order.setStatus(OrderStatus.CANCELLED);
        return orderMapper.toResponse(orderRepository.save(order));
    }

    // ------------------------------------------------------------------ //
    //  Private helpers                                                     //
    // ------------------------------------------------------------------ //

    private Order findOrThrow(UUID id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    private void validateTransition(OrderStatus current, OrderStatus next) {
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, EnumSet.noneOf(OrderStatus.class));
        if (!allowed.contains(next)) {
            throw new InvalidOrderStateException(
                    "Cannot transition order from " + current + " to " + next
                    + ". Allowed transitions: " + allowed);
        }
    }
}
