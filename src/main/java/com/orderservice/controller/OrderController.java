package com.orderservice.controller;

import com.orderservice.dto.CreateOrderRequest;
import com.orderservice.dto.OrderResponse;
import com.orderservice.dto.ProcessOrderRequest;
import com.orderservice.exception.ErrorResponse;
import com.orderservice.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Order management endpoints")
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "Create a new order",
            description = "Creates a new order for the specified user")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Order created"),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/400"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/404"),
            @ApiResponse(responseCode = "500", ref = "#/components/responses/500")
    })
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @RequestHeader(value = "X-User-Id", required = true) Long userId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createOrder(request, userId));
    }

    @Operation(summary = "Get order by order number",
            description= "Retrieves a specific order by order number. Only returns the order if it belongs to the user.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order found"),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/400"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/404"),
            @ApiResponse(responseCode = "500", ref = "#/components/responses/500")
    })
    @GetMapping("/{orderNumber}")
    public ResponseEntity<OrderResponse> getOrder(
            @PathVariable String orderNumber,
            @RequestHeader(value = "X-User-Id", required = true) Long userId) {
        return ResponseEntity.ok(orderService.getOrder(orderNumber, userId));
    }

    @Operation(summary = "List all orders for a user",
            description = "Retrieves all orders for the specified user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of orders"),
            @ApiResponse(responseCode = "400", ref = "#/components/responses/400"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/404"),
            @ApiResponse(responseCode = "500", ref = "#/components/responses/500")
    })
    @GetMapping
    public ResponseEntity<List<OrderResponse>> listOrders(
            @RequestHeader(value = "X-User-Id", required = true) Long userId) {
        return ResponseEntity.ok(orderService.listOrders(userId));
    }

    @Operation(
            summary = "Process an order",
            description = """
                    Advances an order through its lifecycle:
                    - PENDING → PROCESSING
                    - PROCESSING → COMPLETED (default) or FAILED (when `outcome: FAIL` is provided)
                    Returns 409 if the order is already in a terminal state (COMPLETED or FAILED).
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order processed"),
            @ApiResponse(responseCode = "404", ref = "#/components/responses/404"),
            @ApiResponse(responseCode = "409", description = "Invalid state transition",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", ref = "#/components/responses/500")
    })
    @PostMapping("/{orderNumber}/process")
    public ResponseEntity<OrderResponse> processOrder(
            @PathVariable String orderNumber,
            @RequestBody(required = false) ProcessOrderRequest request) {
        return ResponseEntity.ok(orderService.processOrder(orderNumber, request));
    }
}