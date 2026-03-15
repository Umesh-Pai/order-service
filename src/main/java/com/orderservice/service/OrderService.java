package com.orderservice.service;

import com.orderservice.dto.CreateOrderRequest;
import com.orderservice.dto.OrderResponse;
import com.orderservice.dto.ProcessOrderRequest;

import java.util.List;

public interface OrderService {

    OrderResponse createOrder(CreateOrderRequest request, Long userId);

    OrderResponse getOrder(String orderNumber, Long userId);

    List<OrderResponse> listOrders(Long userId);

    OrderResponse processOrder(String orderNumber, ProcessOrderRequest request);
}