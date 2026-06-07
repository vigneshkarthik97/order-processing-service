package com.peerislands.orderservice.repository;

import com.peerislands.orderservice.entity.Order;
import com.peerislands.orderservice.entity.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Spring Data JPA repository for {@link Order} entities.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {

    /**
     * Returns a paginated slice filtered to a specific status.
     */
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    /**
     * Bulk-promotes all PENDING orders to PROCESSING in a single UPDATE statement.
     * Returns the number of rows affected so it can be logged.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Order o SET o.status = com.peerislands.orderservice.entity.OrderStatus.PROCESSING " +
           "WHERE o.status = com.peerislands.orderservice.entity.OrderStatus.PENDING")
    int bulkUpdatePendingToProcessing();
}
