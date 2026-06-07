package com.peerislands.orderservice.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Standard error envelope returned for all 4xx / 5xx responses.
 * Shape: { timestamp, status, error, message, path }
 */
@Getter
@Builder
public class ErrorResponse {

    private LocalDateTime timestamp;
    private int status;
    private String error;
    private String message;
    private String path;
}
