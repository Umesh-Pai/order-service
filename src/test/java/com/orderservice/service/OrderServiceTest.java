package com.orderservice.service;

import com.orderservice.domain.Order;
import com.orderservice.domain.OrderItem;
import com.orderservice.domain.OrderStatus;
import com.orderservice.dto.CreateOrderItemRequest;
import com.orderservice.dto.CreateOrderRequest;
import com.orderservice.dto.OrderResponse;
import com.orderservice.dto.ProcessOrderRequest;
import com.orderservice.dto.ProcessOrderRequest.ProcessOutcome;
import com.orderservice.exception.InvalidOrderStateException;
import com.orderservice.exception.OrderNotFoundException;
import com.orderservice.exception.UserNotFoundException;
import com.orderservice.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserService userService;

    @InjectMocks
    private OrderServiceImpl orderService;

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long UNKNOWN_USER_ID = 999L;

    private String orderNumber;
    private Order pendingOrder;
    private Order processingOrder;

    @BeforeEach
    void setUp() {
        orderNumber = "ORD-20240314-1001";

        OrderItem item = OrderItem.builder()
                .id(1L)
                .productName("Widget A")
                .quantity(2)
                .price(new BigDecimal("10.00"))
                .build();

        pendingOrder = Order.builder()
                .orderNumber(orderNumber)
                .userId(USER_ID)
                .items(List.of(item))
                .totalAmount(new BigDecimal("20.00"))
                .status(OrderStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        processingOrder = Order.builder()
                .orderNumber(orderNumber)
                .userId(USER_ID)
                .items(List.of(item))
                .totalAmount(new BigDecimal("20.00"))
                .status(OrderStatus.PROCESSING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    // -----------------------------------------------------------------------
    // createOrder
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("createOrder")
    class CreateOrder {

        @Test
        @DisplayName("should save order with PENDING status and correct total")
        void shouldSaveOrderWithPendingStatusAndCorrectTotal() {
            CreateOrderRequest request = new CreateOrderRequest(
                    List.of(
                            new CreateOrderItemRequest("Widget A", 2, new BigDecimal("10.00")),
                            new CreateOrderItemRequest("Widget B", 1, new BigDecimal("5.50"))
                    )
            );

            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.createOrder(request, USER_ID);

            ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
            verify(orderRepository).save(captor.capture());
            verify(userService).validateUserExists(USER_ID);

            Order saved = captor.getValue();
            assertThat(saved.getUserId()).isEqualTo(USER_ID);
            assertThat(saved.getStatus()).isEqualTo(OrderStatus.PENDING);
            assertThat(saved.getItems()).hasSize(2);
            assertThat(saved.getTotalAmount()).isEqualByComparingTo(new BigDecimal("25.50"));
            assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
            assertThat(response.totalAmount()).isEqualByComparingTo(new BigDecimal("25.50"));
        }

        @Test
        @DisplayName("should calculate total correctly for single item")
        void shouldCalculateTotalForSingleItem() {
            CreateOrderRequest request = new CreateOrderRequest(
                    List.of(new CreateOrderItemRequest("Gadget", 3, new BigDecimal("7.99")))
            );

            when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

            orderService.createOrder(request, USER_ID);

            ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
            verify(orderRepository).save(captor.capture());

            // total = 3 * 7.99 = 23.97
            assertThat(captor.getValue().getTotalAmount()).isEqualByComparingTo(new BigDecimal("23.97"));
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void shouldThrowWhenUserNotFound() {
            CreateOrderRequest request = new CreateOrderRequest(
                    List.of(new CreateOrderItemRequest("Widget A", 1, new BigDecimal("10.00")))
            );

            doThrow(new UserNotFoundException(UNKNOWN_USER_ID))
                    .when(userService).validateUserExists(UNKNOWN_USER_ID);

            assertThatThrownBy(() -> orderService.createOrder(request, UNKNOWN_USER_ID))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessage("User not found");

            verify(orderRepository, never()).save(any());
        }
    }

    // -----------------------------------------------------------------------
    // getOrder
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("getOrder")
    class GetOrder {

        @Test
        @DisplayName("should return response when order exists for user")
        void shouldReturnResponseWhenOrderExists() {
            when(orderRepository.findByOrderNumberAndUserId(orderNumber, USER_ID))
                    .thenReturn(Optional.of(pendingOrder));

            OrderResponse response = orderService.getOrder(orderNumber, USER_ID);

            assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
            verify(userService).validateUserExists(USER_ID);
        }

        @Test
        @DisplayName("should throw OrderNotFoundException when order does not exist")
        void shouldThrowWhenOrderNotFound() {
            when(orderRepository.findByOrderNumberAndUserId(orderNumber, USER_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.getOrder(orderNumber, USER_ID))
                    .isInstanceOf(OrderNotFoundException.class)
                    .hasMessageContaining(orderNumber);
        }

        @Test
        @DisplayName("should throw OrderNotFoundException when order belongs to a different user")
        void shouldThrowWhenOrderBelongsToDifferentUser() {
            when(orderRepository.findByOrderNumberAndUserId(orderNumber, OTHER_USER_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.getOrder(orderNumber, OTHER_USER_ID))
                    .isInstanceOf(OrderNotFoundException.class)
                    .hasMessageContaining(orderNumber);
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void shouldThrowWhenUserNotFound() {
            doThrow(new UserNotFoundException(UNKNOWN_USER_ID))
                    .when(userService).validateUserExists(UNKNOWN_USER_ID);

            assertThatThrownBy(() -> orderService.getOrder(orderNumber, UNKNOWN_USER_ID))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessage("User not found");

            verify(orderRepository, never()).findByOrderNumberAndUserId(any(), any());
        }
    }

    // -----------------------------------------------------------------------
    // listOrders
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("listOrders")
    class ListOrders {

        @Test
        @DisplayName("should return orders belonging to the user")
        void shouldReturnOrdersForUser() {
            when(orderRepository.findAllByUserId(USER_ID))
                    .thenReturn(List.of(pendingOrder, processingOrder));

            List<OrderResponse> result = orderService.listOrders(USER_ID);

            assertThat(result).hasSize(2);
            verify(userService).validateUserExists(USER_ID);
        }

        @Test
        @DisplayName("should return empty list when user has no orders")
        void shouldReturnEmptyListWhenUserHasNoOrders() {
            when(orderRepository.findAllByUserId(USER_ID)).thenReturn(Collections.emptyList());

            assertThat(orderService.listOrders(USER_ID)).isEmpty();
        }

        @Test
        @DisplayName("should throw UserNotFoundException when user does not exist")
        void shouldThrowWhenUserNotFound() {
            doThrow(new UserNotFoundException(UNKNOWN_USER_ID))
                    .when(userService).validateUserExists(UNKNOWN_USER_ID);

            assertThatThrownBy(() -> orderService.listOrders(UNKNOWN_USER_ID))
                    .isInstanceOf(UserNotFoundException.class)
                    .hasMessage("User not found");

            verify(orderRepository, never()).findAllByUserId(any());
        }
    }

    // -----------------------------------------------------------------------
    // processOrder – state machine
    // -----------------------------------------------------------------------

    @Nested
    @DisplayName("processOrder")
    class ProcessOrder {

        @Test
        @DisplayName("PENDING → PROCESSING when process is called")
        void pendingShouldTransitionToProcessing() {
            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(pendingOrder));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.processOrder(orderNumber, null);

            assertThat(response.status()).isEqualTo(OrderStatus.PROCESSING);
        }

        @Test
        @DisplayName("PROCESSING → COMPLETED by default")
        void processingShouldTransitionToCompleted() {
            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(processingOrder));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.processOrder(orderNumber, null);

            assertThat(response.status()).isEqualTo(OrderStatus.COMPLETED);
        }

        @Test
        @DisplayName("PROCESSING → COMPLETED when outcome is COMPLETE")
        void processingShouldTransitionToCompletedWhenOutcomeIsComplete() {
            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(processingOrder));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.processOrder(orderNumber, new ProcessOrderRequest(ProcessOutcome.COMPLETE));

            assertThat(response.status()).isEqualTo(OrderStatus.COMPLETED);
        }

        @Test
        @DisplayName("PROCESSING → FAILED when outcome is FAIL")
        void processingShouldTransitionToFailedWhenOutcomeIsFail() {
            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(processingOrder));
            when(orderRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            OrderResponse response = orderService.processOrder(orderNumber, new ProcessOrderRequest(ProcessOutcome.FAIL));

            assertThat(response.status()).isEqualTo(OrderStatus.FAILED);
        }

        @Test
        @DisplayName("should throw InvalidOrderStateException for COMPLETED order")
        void shouldThrowForCompletedOrder() {
            Order completedOrder = Order.builder()
                    .orderNumber(orderNumber)
                    .userId(USER_ID)
                    .items(List.of())
                    .totalAmount(BigDecimal.ZERO)
                    .status(OrderStatus.COMPLETED)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(completedOrder));

            assertThatThrownBy(() -> orderService.processOrder(orderNumber, null))
                    .isInstanceOf(InvalidOrderStateException.class)
                    .hasMessageContaining("COMPLETED");
        }

        @Test
        @DisplayName("should throw InvalidOrderStateException for FAILED order")
        void shouldThrowForFailedOrder() {
            Order failedOrder = Order.builder()
                    .orderNumber(orderNumber)
                    .userId(USER_ID)
                    .items(List.of())
                    .totalAmount(BigDecimal.ZERO)
                    .status(OrderStatus.FAILED)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.of(failedOrder));

            assertThatThrownBy(() -> orderService.processOrder(orderNumber, null))
                    .isInstanceOf(InvalidOrderStateException.class)
                    .hasMessageContaining("FAILED");
        }

        @Test
        @DisplayName("should throw OrderNotFoundException when order does not exist")
        void shouldThrowWhenOrderNotFound() {
            when(orderRepository.findByOrderNumber(orderNumber)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> orderService.processOrder(orderNumber, null))
                    .isInstanceOf(OrderNotFoundException.class);
        }
    }
}