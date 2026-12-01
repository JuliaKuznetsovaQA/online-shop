package com.kuznetsova.online_shop.controllers;

import com.kuznetsova.online_shop.models.Product;
import com.kuznetsova.online_shop.models.User;
import com.kuznetsova.online_shop.repositories.ProductRepository;
import com.kuznetsova.online_shop.repositories.UserRepository;
import com.kuznetsova.online_shop.services.OrderService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    // 1. Добавить товар в корзину из поиска/каталога
    @PostMapping("/cart/add")
    public String addToCart(@RequestParam Long productId,
                            @RequestParam(defaultValue = "1") Integer quantity,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        Map<Long, Integer> cart = getCart(session);
        cart.merge(productId, quantity, Integer::sum); // Если товар уже в корзине — прибавляем количество
        session.setAttribute("cart", cart);

        redirectAttributes.addFlashAttribute("cartMessage", "Товар добавлен в корзину! Позиций в корзине: " + cart.size());
        return "redirect:/products";
    }

    // 2. Очистить корзину
    @PostMapping("/cart/clear")
    public String clearCart(HttpSession session) {
        session.removeAttribute("cart");
        return "redirect:/orders";
    }

    // 3. Страница корзины и оформления заказа
    @GetMapping
    public String cartPage(Model model, Principal principal, HttpSession session) {
        fillCartModel(model, principal, session);
        return "orders/index";
    }

    // 4. Оформить общий заказ из всех товаров в корзине
    @PostMapping
    public String createOrder(Principal principal, HttpSession session, Model model) {
        Map<Long, Integer> cart = getCart(session);
        try {
            User currentUser = getCurrentUser(principal);
            orderService.createOrder(currentUser.getId(), cart);
            session.removeAttribute("cart"); // Очищаем корзину после успешной покупки
            return "redirect:/orders/history?success";
        } catch (ConcurrencyFailureException e) {
            model.addAttribute("errorMessage", "К сожалению, один из товаров только что купил другой пользователь.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }

        fillCartModel(model, principal, session);
        return "orders/index";
    }

    @GetMapping("/history")
    public String myOrdersPage(Model model, Principal principal) {
        User currentUser = getCurrentUser(principal);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("orders", orderService.getUserOrders(currentUser.getId()));
        return "orders/history";
    }

    // Обновить количество конкретного товара в корзине
    @PostMapping("/cart/update")
    public String updateCartItem(@RequestParam Long productId,
                                 @RequestParam Integer quantity,
                                 HttpSession session) {
        Map<Long, Integer> cart = getCart(session);
        if (quantity == null || quantity <= 0) {
            cart.remove(productId);
        } else {
            cart.put(productId, quantity);
        }
        session.setAttribute("cart", cart);
        return "redirect:/orders";
    }

    // Удалить один товар из корзины
    @PostMapping("/cart/remove")
    public String removeFromCart(@RequestParam Long productId,
                                 HttpSession session) {
        Map<Long, Integer> cart = getCart(session);
        cart.remove(productId);
        session.setAttribute("cart", cart);
        return "redirect:/orders";
    }

    private void fillCartModel(Model model, Principal principal, HttpSession session) {
        model.addAttribute("currentUser", getCurrentUser(principal));
        Map<Long, Integer> cart = getCart(session);

        List<Product> cartProducts = productRepository.findAllById(cart.keySet());
        BigDecimal totalSum = BigDecimal.ZERO;
        for (Product p : cartProducts) {
            int qty = cart.getOrDefault(p.getId(), 0);
            totalSum = totalSum.add(p.getPrice().multiply(BigDecimal.valueOf(qty)));
        }

        model.addAttribute("cart", cart);
        model.addAttribute("cartProducts", cartProducts);
        model.addAttribute("totalSum", totalSum);
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Integer> getCart(HttpSession session) {
        Map<Long, Integer> cart = (Map<Long, Integer>) session.getAttribute("cart");
        if (cart == null) {
            cart = new HashMap<>();
            session.setAttribute("cart", cart);
        }
        return cart;
    }

    private User getCurrentUser(Principal principal) {
        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalArgumentException("Пользователь не найден"));
    }
}
