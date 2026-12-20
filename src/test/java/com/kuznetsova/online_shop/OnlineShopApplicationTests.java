package com.kuznetsova.online_shop;

import com.kuznetsova.online_shop.catalog.internal.Category;
import com.kuznetsova.online_shop.catalog.internal.Product;
import com.kuznetsova.online_shop.auth.internal.User;
import com.kuznetsova.online_shop.catalog.internal.CategoryRepository;
import com.kuznetsova.online_shop.catalog.internal.ProductRepository;
import com.kuznetsova.online_shop.auth.internal.UserRepository;
import com.kuznetsova.online_shop.sales.internal.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class OnlineShopApplicationTests {

	@Autowired private OrderService orderService;
	@Autowired private UserRepository userRepository;
	@Autowired private CategoryRepository categoryRepository;
	@Autowired private ProductRepository productRepository;

	private final Random random = new Random();

	@Test
	void createOrder_shouldDecreaseStock_whenEnoughProducts() {
		User user = createRandomUser();
		Category category = createRandomCategory();

		int initialStock = 10 + random.nextInt(20);
		int buyQuantity = 1 + random.nextInt(5);
		Product product = createRandomProduct(category, initialStock);

		orderService.createOrder(user.getId(), Map.of(product.getId(), buyQuantity));

		Product updated = productRepository.findById(product.getId()).orElseThrow();
		assertEquals(initialStock - buyQuantity, updated.getStockQuantity());
	}

	@Test
	void createOrder_shouldRollbackEntireTransaction_whenSecondProductOutOfStock() {
		final Long userId = createRandomUser().getId();
		Category category = createRandomCategory();

		int firstProductStock = 5 + random.nextInt(10);
		Product p1 = createRandomProduct(category, firstProductStock);
		Product p2 = createRandomProduct(category, 1);

		// Первый товар есть в наличии, а второго заказываем больше остатка (5 шт. при остатке 1)
		Map<Long, Integer> cart = Map.of(p1.getId(), 2, p2.getId(), 5);

		assertThrows(IllegalStateException.class, () -> orderService.createOrder(userId, cart));

		// Проверяем откат: остаток первого товара не должен измениться
		Product p1AfterRollback = productRepository.findById(p1.getId()).orElseThrow();
		Product p2AfterRollback = productRepository.findById(p2.getId()).orElseThrow();
		assertEquals(firstProductStock, p1AfterRollback.getStockQuantity());
		assertEquals(1, p2AfterRollback.getStockQuantity());
	}

	private User createRandomUser() {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		User user = new User();
		user.setName("User_" + suffix);
		user.setEmail("user_" + suffix + "@test.ru");
		user.setPassword("hashed_" + suffix);
		return userRepository.save(user);
	}

	private Category createRandomCategory() {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		return categoryRepository.save(new Category(null, "Category_" + suffix));
	}

	private Product createRandomProduct(Category category, int stock) {
		String suffix = UUID.randomUUID().toString().substring(0, 8);
		BigDecimal price = BigDecimal.valueOf(100 + random.nextInt(9900));
		return productRepository.save(
				new Product(null, "Product_" + suffix, "Desc_" + suffix, price, stock, category)
		);
	}
}
