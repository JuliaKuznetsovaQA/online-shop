package com.kuznetsova.online_shop.utils;

import com.kuznetsova.online_shop.models.Category;
import com.kuznetsova.online_shop.models.Product;
import com.kuznetsova.online_shop.models.User;
import com.kuznetsova.online_shop.repositories.CategoryRepository;
import com.kuznetsova.online_shop.repositories.ProductRepository;
import com.kuznetsova.online_shop.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
@Profile("!test")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private  final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.products-count:100000}")
    private int productsCount;
    @Override
    public void run(String... args) {
        // Заполнение данными только если база пустая
        if (categoryRepository.count() == 0) {
            Category electronics = new Category(null, "Электроника");
            Category books = new Category(null, "Книги");
            Category clothes = new Category(null, "Одежда");

            categoryRepository.saveAll(List.of(electronics, books, clothes));

            Product p1 = new Product(null, "Ноутбук MacBook Air", "Тонкий и легкий ноутбук", new BigDecimal("115000.00"), 10, electronics);
            Product p2 = new Product(null, "Смартфон iPhone 15", "Флагманский смартфон", new BigDecimal("85000.00"), 15, electronics);
            Product p3 = new Product(null, "Чистый код (Роберт Мартин)", "Книга по разработке ПО", new BigDecimal("2500.00"), 30, books);
            Product p4 = new Product(null, "Охота на овец", "Харуки Мураками. Охота на овец", new BigDecimal("320.00"), 20, books);
            Product p5 = new Product(null, "Худи оверсайз", "Теплое черное худи", new BigDecimal("4500.00"), 50, clothes);

            productRepository.saveAll(List.of(p1, p2, p3, p4, p5));
        }
        if (productRepository.count() < productsCount) {
            System.out.println("Начинаем генерацию " + productsCount + " товаров...");
            List<Category> categories = categoryRepository.findAll();
            Random random = new Random();
            List<Product> batch = new ArrayList<>(10_000);

            for (int i = 1; i <= productsCount; i++) {
                Category randomCat = categories.get(random.nextInt(categories.size()));
                BigDecimal randomPrice = BigDecimal.valueOf(500 + random.nextInt(199_500)); // цена от 500 до 200 000
                batch.add(new Product(
                        null,
                        "Тестовый товар #" + i,
                        "Описание товара для нагрузочного теста",
                        randomPrice,
                        random.nextInt(100) + 1,
                        randomCat
                ));

                // Сохраняем порциями по 10 000 штук, чтобы не перегружать память
                if (batch.size() == 10_000 || i == productsCount) {
                    productRepository.saveAll(batch);
                    batch.clear();
                }
            }
            System.out.println(productsCount + " товаров успешно загружены в БД!");
        }
        if (userRepository.findByEmail("admin@shop.ru").isEmpty()) {
            User admin = new User();
            admin.setName("Администратор");
            admin.setEmail("admin@shop.ru");
            admin.setPassword(passwordEncoder.encode("admin123"));
            userRepository.save(admin);
        }

    }
}
