package com.kuznetsova.online_shop.notification.internal;

import com.kuznetsova.online_shop.shared.events.OrderCreatedEvent;

public interface OrderObserver {
    void onOrderCreated(OrderCreatedEvent event);
}
