package com.kuznetsova.online_shop.observers;

public interface OrderObserver {
    void onOrderCreated(OrderCreatedEvent event);
}
