package com.kuznetsova.online_shop.notification.internal;

import com.kuznetsova.online_shop.shared.events.OrderCreatedEvent;
import org.springframework.stereotype.Component;

@Component
public class EmailReceiptObserver implements OrderObserver {
    @Override
    public void onOrderCreated(OrderCreatedEvent event) {
        System.out.println("[OBSERVER - EMAIL] Отправлен чек на " + event.userEmail() +
                " за заказ #" + event.orderId() + " на сумму " + event.totalPrice() + " руб.");
    }
}

