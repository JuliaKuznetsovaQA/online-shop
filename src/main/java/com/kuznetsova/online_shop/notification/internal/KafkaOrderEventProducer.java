package com.kuznetsova.online_shop.notification.internal;

import com.kuznetsova.online_shop.shared.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
class KafkaOrderEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderCommitted(OrderCreatedEvent event) {
        try {
            String jsonPayload = objectMapper.writeValueAsString(event);
            String key = String.valueOf(event.orderId());
            kafkaTemplate.send("order-created-events", key, jsonPayload);
            System.out.println("[KAFKA PRODUCER] Событие " + event.eventId() +
                    " для заказа #" + event.orderId() + " отправлено в топик order-created-events");
        } catch (Exception e) {
            System.err.println("[KAFKA PRODUCER ERROR] Не удалось отправить событие в Kafka: " + e.getMessage());
        }
    }
}
