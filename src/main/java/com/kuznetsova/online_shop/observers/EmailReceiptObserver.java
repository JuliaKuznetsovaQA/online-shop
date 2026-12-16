package com.kuznetsova.online_shop.observers;

import org.springframework.stereotype.Component;

@Component
public class EmailReceiptObserver implements OrderObserver {
    @Override
    public void onOrderCreated(OrderCreatedEvent event) {
        System.out.println("[OBSERVER - EMAIL] Отправлен чек на " + event.userEmail() +
                " за заказ #" + event.orderId() + " на сумму " + event.totalPrice() + " руб.");
    }
}

