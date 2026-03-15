package com.orderservice.service;

import com.orderservice.domain.Order;
import com.orderservice.domain.OrderItem;
import com.orderservice.domain.OrderStatus;
import com.orderservice.dto.*;
import com.orderservice.dto.ProcessOrderRequest.ProcessOutcome;
import com.orderservice.exception.InvalidOrderStateException;
import com.orderservice.exception.OrderNotFoundException;
import com.orderservice.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final UserService userService;

    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, Long userId) {
        userService.validateUserExists(userId);
        log.info("Creating order for customer Id: {}", userId);

        List<OrderItem> items = request.items().stream()
                .map(this::toOrderItem)
                .toList();

        BigDecimal totalAmount = items.stream()
                .map(item -> item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = Order.builder()
                .userId(userId)
                .orderNumber(generateOrderNumber())
                .items(items)
                .totalAmount(totalAmount)
                .status(OrderStatus.PENDING)
                .build();

        items.forEach(item -> item.setOrder(order));

        Order saved = orderRepository.save(order);
        log.info("Order created with order number: {}", saved.getOrderNumber());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrder(String orderNumber, Long userId) {
        log.info("Retrieving order with order number: {}", orderNumber);
        userService.validateUserExists(userId);
        return orderRepository.findByOrderNumberAndUserId(orderNumber, userId)
                .map(this::toResponse)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> listOrders(Long userId) {
        log.info("Retrieving orders for customer Id: {}", userId);
        userService.validateUserExists(userId);
        return orderRepository.findAllByUserId(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public OrderResponse processOrder(String orderNumber, ProcessOrderRequest request) {
        log.info("Processing order: {}", orderNumber);

        Order order = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));

        OrderStatus next = resolveNextStatus(order.getStatus(), request);
        log.info("Order {} transitioning {} -> {}", orderNumber, order.getStatus(), next);

        order.setStatus(next);
        return toResponse(orderRepository.save(order));
    }

    private OrderStatus resolveNextStatus(OrderStatus current, ProcessOrderRequest request) {
        return switch (current) {
            case PENDING -> OrderStatus.PROCESSING;
            case PROCESSING -> isFailureRequested(request) ? OrderStatus.FAILED : OrderStatus.COMPLETED;
            case COMPLETED, FAILED -> throw new InvalidOrderStateException(
                    String.format("Cannot process an order in '%s' state. The order has reached a terminal state.", current)
            );
        };
    }

    private boolean isFailureRequested(ProcessOrderRequest request) {
        return request != null && request.outcome() == ProcessOutcome.FAIL;
    }

    private OrderItem toOrderItem(CreateOrderItemRequest req) {
        return OrderItem.builder()
                .productName(req.productName())
                .quantity(req.quantity())
                .price(req.price())
                .build();
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(item.getProductName(), item.getQuantity(), item.getPrice()))
                .toList();

        return new OrderResponse(
                order.getOrderNumber(),
                itemResponses,
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    private String generateOrderNumber() {
        String date = LocalDate.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = startOfDay.plusDays(1);

        long sequence = orderRepository.countByCreatedAtBetween(startOfDay, endOfDay)+ 1;
        return "ORD-" + date + "-" + String.format("%04d", sequence);
    }
}