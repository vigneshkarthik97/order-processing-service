package com.peerislands.orderservice.scheduler;

import com.peerislands.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background job that promotes PENDING orders to PROCESSING on a fixed cadence.
 * <p>
 * The interval is configurable via {@code app.scheduler.pending-to-processing-rate-ms}
 * (default 300 000 ms = 5 minutes), making it straightforward to override in tests
 * or any deployment environment without code changes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderStatusScheduler {

    private final OrderRepository orderRepository;

    /**
     * Finds all PENDING orders and transitions them to PROCESSING in a single
     * bulk UPDATE, avoiding N+1 database round-trips.
     *
     * <p>The fixedRateString reads from application properties so the value can
     * be overridden per environment (e.g. a very large number in tests).
     */
    @Scheduled(fixedRateString = "${app.scheduler.pending-to-processing-rate-ms:300000}")
    public void promotePendingOrders() {
        log.info("Scheduler tick: promoting PENDING orders to PROCESSING");
        int updated = orderRepository.bulkUpdatePendingToProcessing();
        log.info("Scheduler tick complete: {} order(s) transitioned PENDING → PROCESSING", updated);
    }
}
