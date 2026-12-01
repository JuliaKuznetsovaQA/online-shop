package com.kuznetsova.online_shop.controllers;

import com.kuznetsova.online_shop.models.Product;
import com.kuznetsova.online_shop.repositories.CategoryRepository;
import com.kuznetsova.online_shop.repositories.UserRepository;
import com.kuznetsova.online_shop.services.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    @GetMapping
    public String listProducts(
            @RequestParam(required = false) Long id,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(defaultValue = "0") int page,
            Model model,
            Principal principal) {

        if (principal != null) {
            userRepository.findByEmail(principal.getName())
                    .ifPresent(user -> model.addAttribute("currentUser", user));
        }

        Page<Product> productPage;

        if (id != null) {
            List<Product> singleProduct = productService.findById(id).map(List::of).orElse(List.of());
            productPage = new PageImpl<>(singleProduct);
        } else {
            String searchTitle = (title != null) ? title.trim() : "";
            productPage = productService.searchProducts(searchTitle, categoryId, minPrice, maxPrice, PageRequest.of(page, 20));
        }

        model.addAttribute("productPage", productPage);
        model.addAttribute("categories", categoryRepository.findAll());
        return "products/index";
    }
}
