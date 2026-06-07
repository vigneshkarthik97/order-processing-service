package com.peerislands.orderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point for the Order Processing Service.
 *
 * <p>@EnableScheduling activates Spring's task-scheduling infrastructure so
 * {@link com.peerislands.orderservice.scheduler.OrderStatusScheduler} is
 * registered and runs on its configured fixed-rate interval.
 */
@SpringBootApplication
@EnableScheduling
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}
