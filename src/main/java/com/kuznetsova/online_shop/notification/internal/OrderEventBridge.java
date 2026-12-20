package com.kuznetsova.online_shop.notification.internal;

import com.kuznetsova.online_shop.shared.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

@Component
@RequiredArgsConstructor
public class OrderEventBridge {

    private final List<OrderObserver> observers;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCommitted(OrderCreatedEvent event) {
        observers.forEach(observer -> observer.onOrderCreated(event));
    }
}
