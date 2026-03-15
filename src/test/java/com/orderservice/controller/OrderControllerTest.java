package com.orderservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderservice.domain.OrderStatus;
import com.orderservice.dto.CreateOrderItemRequest;
import com.orderservice.dto.CreateOrderRequest;
import com.orderservice.dto.OrderItemResponse;
import com.orderservice.dto.OrderResponse;
import com.orderservice.dto.ProcessOrderRequest;
import com.orderservice.dto.ProcessOrderRequest.ProcessOutcome;
import com.orderservice.exception.InvalidOrderStateException;
import com.orderservice.exception.OrderNotFoundException;
import com.orderservice.exception.UserNotFoundException;
import com.orderservice.service.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @Autowired
    private ObjectMapper objectMapper;

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long UNKNOWN_USER_ID = 999L;

    private String orderNumber;
    private OrderResponse sampleResponse;

    @BeforeEach
    void setUp() {
        orderNumber = "ORD-20240314-1001";
        sampleResponse = new OrderResponse(
                orderNumber,
                List.of(new OrderItemResponse("Widget A", 2, new BigDecimal("10.00"))),
                new BigDecimal("20.00"),
                OrderStatus.PENDING,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    // -----------------------------------------------------------------------
    // POST /orders
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("POST /orders")
    class CreateOrder {

        @Test
        @DisplayName("should return 201 with order response for valid request")
        void shouldReturn201ForValidRequest() throws Exception {
            CreateOrderRequest request = new CreateOrderRequest(
                    List.of(new CreateOrderItemRequest("Widget A", 2, new BigDecimal("10.00")))
            );

            when(orderService.createOrder(any(), any())).thenReturn(sampleResponse);

            mockMvc.perform(post("/orders")
                            .header("X-User-Id", USER_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.orderNumber").value(orderNumber))
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.totalAmount").value(20.00))
                    .andExpect(jsonPath("$.items", hasSize(1)));
        }

        @Test
        @DisplayName("should return 404 when user does not exist")
        void shouldReturn404WhenUserNotFound() throws Exception {
            CreateOrderRequest request = new CreateOrderRequest(
                    List.of(new CreateOrderItemRequest("Widget A", 2, new BigDecimal("10.00")))
            );

            when(orderService.createOrder(any(), any())).thenThrow(new UserNotFoundException(UNKNOWN_USER_ID));

            mockMvc.perform(post("/orders")
                            .header("X-User-Id", USER_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("User not found"));
        }

        @Test
        @DisplayName("should return 400 when userId is null")
        void shouldReturn400WhenUserIdIsNull() throws Exception {
            String body = """
                    {
                      "items": [{ "productName": "Widget", "quantity": 1, "price": 5.00 }]
                    }
                    """;

            mockMvc.perform(post("/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value(containsString("Required header 'X-User-Id' is missing")));
        }

        @Test
        @DisplayName("should return 400 when items list is empty")
        void shouldReturn400WhenItemsListIsEmpty() throws Exception {
            String body = """
                    {
                      "items": []
                    }
                    """;

            mockMvc.perform(post("/orders")
                            .header("X-User-Id", USER_ID)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }

        @Test
        @DisplayName("should return 400 when item quantity is zero")
        void shouldReturn400WhenItemQuantityIsZero() throws Exception {
            String body = """
                    {
                      "items": [{ "productName": "Widget", "quantity": 0, "price": 5.00 }]
                    }
                    """;

            mockMvc.perform(post("/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }

        @Test
        @DisplayName("should return 400 when item price is zero")
        void shouldReturn400WhenItemPriceIsZero() throws Exception {
            String body = """
                    {
                      "userId": 1,
                      "customerName": "Alice",
                      "items": [{ "productName": "Widget", "quantity": 1, "price": 0.00 }]
                    }
                    """;

            mockMvc.perform(post("/orders")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    // -----------------------------------------------------------------------
    // GET /orders/{orderNumber}
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("GET /orders/{orderNumber}")
    class GetOrder {

        @Test
        @DisplayName("should return 200 with order when found")
        void shouldReturn200WhenOrderFound() throws Exception {
            when(orderService.getOrder(orderNumber, USER_ID)).thenReturn(sampleResponse);

            mockMvc.perform(get("/orders/{orderNumber}", orderNumber)
                            .header("X-User-Id", USER_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.orderNumber").value(orderNumber));
        }

        @Test
        @DisplayName("should return 404 when order not found")
        void shouldReturn404WhenOrderNotFound() throws Exception {
            when(orderService.getOrder(orderNumber, USER_ID)).thenThrow(new OrderNotFoundException(orderNumber));

            mockMvc.perform(get("/orders/{orderNumber}", orderNumber)
                            .header("X-User-Id", USER_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value(containsString(orderNumber)));
        }

        @Test
        @DisplayName("should return 400 when X-User-Id header is missing")
        void shouldReturn404WhenUserIdHeaderIsMissing() throws Exception {
            when(orderService.getOrder(eq(orderNumber), isNull()))
                    .thenThrow(new UserNotFoundException(null));

            mockMvc.perform(get("/orders/{orderNumber}", orderNumber))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("Required header 'X-User-Id' is missing"));
        }

        @Test
        @DisplayName("should return 404 when X-User-Id does not exist")
        void shouldReturn404WhenUserIdDoesNotExist() throws Exception {
            when(orderService.getOrder(orderNumber, UNKNOWN_USER_ID))
                    .thenThrow(new UserNotFoundException(UNKNOWN_USER_ID));

            mockMvc.perform(get("/orders/{orderNumber}", orderNumber)
                            .header("X-User-Id", UNKNOWN_USER_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("User not found"));
        }

        @Test
        @DisplayName("should return 404 when order belongs to a different user")
        void shouldReturn404WhenOrderBelongsToDifferentUser() throws Exception {
            when(orderService.getOrder(orderNumber, OTHER_USER_ID))
                    .thenThrow(new OrderNotFoundException(orderNumber));

            mockMvc.perform(get("/orders/{orderNumber}", orderNumber)
                            .header("X-User-Id", OTHER_USER_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value(containsString(orderNumber)));
        }
    }

    // -----------------------------------------------------------------------
    // GET /orders
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("GET /orders")
    class ListOrders {

        @Test
        @DisplayName("should return 200 with list of orders for user")
        void shouldReturn200WithOrderList() throws Exception {
            when(orderService.listOrders(USER_ID)).thenReturn(List.of(sampleResponse));

            mockMvc.perform(get("/orders")
                            .header("X-User-Id", USER_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }

        @Test
        @DisplayName("should return 200 with empty list when user has no orders")
        void shouldReturn200WithEmptyListWhenUserHasNoOrders() throws Exception {
            when(orderService.listOrders(USER_ID)).thenReturn(List.of());

            mockMvc.perform(get("/orders")
                            .header("X-User-Id", USER_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        @DisplayName("should return 400 when X-User-Id header is missing")
        void shouldReturn400WhenUserIdHeaderIsMissing() throws Exception {
            when(orderService.listOrders(isNull()))
                    .thenThrow(new UserNotFoundException(null));

            mockMvc.perform(get("/orders"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value("Required header 'X-User-Id' is missing"));
        }

        @Test
        @DisplayName("should return 404 when X-User-Id does not exist")
        void shouldReturn404WhenUserIdDoesNotExist() throws Exception {
            when(orderService.listOrders(UNKNOWN_USER_ID))
                    .thenThrow(new UserNotFoundException(UNKNOWN_USER_ID));

            mockMvc.perform(get("/orders")
                            .header("X-User-Id", UNKNOWN_USER_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("User not found"));
        }
    }

    // -----------------------------------------------------------------------
    // POST /orders/{orderNumber}/process
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("POST /orders/{orderNumber}/process")
    class ProcessOrder {

        @Test
        @DisplayName("should return 200 with updated order on valid transition (no body)")
        void shouldReturn200OnValidTransitionNoBody() throws Exception {
            OrderResponse processing = new OrderResponse(
                    orderNumber, List.of(), new BigDecimal("20.00"),
                    OrderStatus.PROCESSING, LocalDateTime.now(), LocalDateTime.now()
            );
            when(orderService.processOrder(eq(orderNumber), any())).thenReturn(processing);

            mockMvc.perform(post("/orders/{orderNumber}/process", orderNumber))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PROCESSING"));
        }

        @Test
        @DisplayName("should return 200 with FAILED status when outcome is FAIL")
        void shouldReturn200WithFailedWhenOutcomeIsFail() throws Exception {
            OrderResponse failed = new OrderResponse(
                    orderNumber, List.of(), new BigDecimal("20.00"),
                    OrderStatus.FAILED, LocalDateTime.now(), LocalDateTime.now()
            );
            when(orderService.processOrder(eq(orderNumber), any())).thenReturn(failed);

            ProcessOrderRequest request = new ProcessOrderRequest(ProcessOutcome.FAIL);

            mockMvc.perform(post("/orders/{orderNumber}/process", orderNumber)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("FAILED"));
        }

        @Test
        @DisplayName("should return 409 when order is in terminal state")
        void shouldReturn409ForTerminalState() throws Exception {
            when(orderService.processOrder(eq(orderNumber), any()))
                    .thenThrow(new InvalidOrderStateException("Cannot process an order in 'COMPLETED' state."));

            mockMvc.perform(post("/orders/{orderNumber}/process", orderNumber))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.error").value("Conflict"));
        }

        @Test
        @DisplayName("should return 404 when order does not exist")
        void shouldReturn404WhenOrderNotFound() throws Exception {
            when(orderService.processOrder(eq(orderNumber), any()))
                    .thenThrow(new OrderNotFoundException(orderNumber));

            mockMvc.perform(post("/orders/{orderNumber}/process", orderNumber))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));
        }
    }
}