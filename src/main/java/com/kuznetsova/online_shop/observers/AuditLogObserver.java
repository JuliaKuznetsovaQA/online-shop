package com.kuznetsova.online_shop.observers;

import org.springframework.stereotype.Component;

@Component
public class AuditLogObserver implements OrderObserver {
    @Override
    public void onOrderCreated(OrderCreatedEvent event) {
        System.out.println("[OBSERVER - AUDIT] Зафиксирован заказ #" + event.orderId() +
                ": пользователь '" + event.userName() +
                "', позиций в чеке: " + event.itemsCount() +
                ", итого: " + event.totalPrice() + " руб.");
    }
}

