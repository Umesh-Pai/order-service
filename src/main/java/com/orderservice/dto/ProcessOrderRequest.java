package com.orderservice.dto;

/**
 * Optional request body for the process order endpoint.
 * <p>
 * When an order is in PROCESSING state, the caller may supply an outcome:
 * <ul>
 *   <li>{@code FAIL}    – transitions the order to FAILED</li>
 *   <li>{@code COMPLETE} or {@code null} – transitions the order to COMPLETED</li>
 * </ul>
 * When an order is in PENDING state the outcome field is ignored and the order
 * always transitions to PROCESSING.
 */
public record ProcessOrderRequest(ProcessOutcome outcome) {

    public enum ProcessOutcome {
        COMPLETE,
        FAIL
    }
}