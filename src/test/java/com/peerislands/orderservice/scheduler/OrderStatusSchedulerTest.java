package com.peerislands.orderservice.scheduler;

import com.peerislands.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderStatusScheduler Unit Tests")
class OrderStatusSchedulerTest {

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderStatusScheduler scheduler;

    @Test
    @DisplayName("promotePendingOrders: calls bulkUpdatePendingToProcessing and logs count")
    void promotePendingOrders_invokesBulkUpdate() {
        when(orderRepository.bulkUpdatePendingToProcessing()).thenReturn(3);

        scheduler.promotePendingOrders();

        verify(orderRepository, times(1)).bulkUpdatePendingToProcessing();
    }

    @Test
    @DisplayName("promotePendingOrders: handles zero pending orders without error")
    void promotePendingOrders_handlesZeroUpdates() {
        when(orderRepository.bulkUpdatePendingToProcessing()).thenReturn(0);

        scheduler.promotePendingOrders();

        verify(orderRepository, times(1)).bulkUpdatePendingToProcessing();
    }

    @Test
    @DisplayName("promotePendingOrders: only calls bulk update — no individual order fetches")
    void promotePendingOrders_doesNotFetchIndividualOrders() {
        when(orderRepository.bulkUpdatePendingToProcessing()).thenReturn(5);

        scheduler.promotePendingOrders();

        // Confirm no findById or findAll calls were made — only the bulk query
        verify(orderRepository, never()).findById(any());
        verify(orderRepository, never()).findAll();
        verify(orderRepository, times(1)).bulkUpdatePendingToProcessing();
    }
}
