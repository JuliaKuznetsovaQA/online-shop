package com.kuznetsova.online_shop.observers;

import com.kuznetsova.online_shop.models.Order;

public record OrderCreatedEvent(Order order) {}
