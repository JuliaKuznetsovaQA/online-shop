package com.kuznetsova.online_shop.observers;

import java.math.BigDecimal;

public record OrderCreatedEvent(
        Long orderId,
        String userName,
        String userEmail,
        int itemsCount,
        BigDecimal totalPrice
) {}
