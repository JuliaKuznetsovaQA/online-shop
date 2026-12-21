package com.kuznetsova.online_shop;

import com.kuznetsova.online_shop.auth.internal.User;
import com.kuznetsova.online_shop.auth.internal.UserRepository;
import com.kuznetsova.online_shop.catalog.api.CatalogApi;
import com.kuznetsova.online_shop.catalog.api.ProductInfoDto;
import com.kuznetsova.online_shop.sales.internal.Order;
import com.kuznetsova.online_shop.sales.internal.OrderRepository;
import com.kuznetsova.online_shop.sales.internal.OrderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@SpringBootTest
class OnlineShopApplicationTests {

	@Autowired
	private OrderService orderService;

	@Autowired
	private OrderRepository orderRepository;

	@Autowired
	private UserRepository userRepository;

	@MockitoBean
	private CatalogApi catalogApi;

	private User testUser;

	@BeforeEach
	void setUp() {
		orderRepository.deleteAll();
		userRepository.deleteAll();

		testUser = new User();
		testUser.setName("Тест Юзер");
		testUser.setEmail("test@shop.ru");
		testUser.setPassword("12345");
		testUser = userRepository.save(testUser);
	}

	@Test
	void createOrder_shouldSaveOrder_whenCatalogConfirmsStock() {
		ProductInfoDto product = new ProductInfoDto(1L, "Ноутбук", "Описание", new BigDecimal("100000.00"), 5, "Электроника");
		when(catalogApi.getProductById(1L)).thenReturn(Optional.of(product));

		Order order = orderService.createOrder(testUser.getId(), Map.of(1L, 2));

		assertThat(order.getId()).isNotNull();
		assertThat(order.getTotalPrice()).isEqualByComparingTo("200000.00");
		verify(catalogApi).reserveStock(1L, 2);
	}

	@Test
	void createOrder_shouldRollbackOrder_whenSecondProductOutOfStock() {
		ProductInfoDto p1 = new ProductInfoDto(1L, "Ноутбук", "Описание", new BigDecimal("100000.00"), 5, "Электроника");
		ProductInfoDto p2 = new ProductInfoDto(2L, "Мышка", "Описание", new BigDecimal("2000.00"), 1, "Электроника");

		when(catalogApi.getProductById(1L)).thenReturn(Optional.of(p1));
		when(catalogApi.getProductById(2L)).thenReturn(Optional.of(p2));
		doThrow(new IllegalStateException("Недостаточно товара")).when(catalogApi).reserveStock(2L, 5);

		assertThatThrownBy(() -> orderService.createOrder(testUser.getId(), Map.of(1L, 1, 2L, 5)))
				.isInstanceOf(IllegalStateException.class);

		assertThat(orderRepository.count()).isZero();
	}
}
