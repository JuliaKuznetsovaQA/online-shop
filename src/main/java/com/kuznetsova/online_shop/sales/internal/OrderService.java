package com.kuznetsova.online_shop.sales.internal;

import java.util.List;
import java.util.Map;

public interface OrderService {
    Order createOrder(Long userId, Map<Long, Integer> productQuantities);
    List<Order> getAllOrders();
    List<Order> getUserOrders(Long userId);
}
