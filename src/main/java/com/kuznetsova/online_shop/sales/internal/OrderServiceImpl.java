package com.kuznetsova.online_shop.sales.internal;

import com.kuznetsova.online_shop.auth.api.UserApi;
import com.kuznetsova.online_shop.auth.api.UserInfoDto;
import com.kuznetsova.online_shop.catalog.api.CatalogApi;
import com.kuznetsova.online_shop.catalog.api.ProductInfoDto;
import com.kuznetsova.online_shop.shared.events.OrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final UserApi userApi;
    private final CatalogApi catalogApi;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public Order createOrder(Long userId, Map<Long, Integer> productQuantities) {
        if (productQuantities == null || productQuantities.isEmpty()) {
            throw new IllegalArgumentException("Корзина пуста! Выберите хотя бы один товар.");
        }

        // Получаем данные пользователя через публичный API модуля auth
        UserInfoDto user = userApi.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));

        Order order = new Order();
        order.setUserId(user.id());
        order.setUserEmail(user.email());
        BigDecimal totalOrderPrice = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : productQuantities.entrySet()) {
            Long productId = entry.getKey();
            Integer quantity = entry.getValue();

            if (quantity == null || quantity <= 0) continue;

            // Получаем товар и списываем остаток через публичный API модуля catalog
            ProductInfoDto product = catalogApi.getProductById(productId)
                    .orElseThrow(() -> new IllegalArgumentException("Товар с ID " + productId + " не найден"));

            // Проверка остатка и списание происходят внутри модуля catalog!
            // При нехватке товара catalog выбросит IllegalStateException, и вся транзакция откатится
            catalogApi.reserveStock(productId, quantity);

            OrderItem item = new OrderItem();
            item.setProductId(product.id());
            item.setProductTitle(product.title());
            item.setQuantity(quantity);
            item.setPrice(product.price());
            order.addItem(item);

            totalOrderPrice = totalOrderPrice.add(product.price().multiply(BigDecimal.valueOf(quantity)));
        }

        if (order.getItems().isEmpty()) {
            throw new IllegalArgumentException("Укажите количество хотя бы для одного товара.");
        }

        order.setTotalPrice(totalOrderPrice);
        Order savedOrder = orderRepository.save(order);

        // Публикуем плоское событие для модуля notification
        eventPublisher.publishEvent(new OrderCreatedEvent(
                UUID.randomUUID().toString(),
                savedOrder.getId(),
                user.name(),
                user.email(),
                savedOrder.getItems().size(),
                savedOrder.getTotalPrice()
        ));

        return savedOrder;
    }

    @Override
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }

    @Override
    public List<Order> getUserOrders(Long userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}
