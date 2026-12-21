package com.kuznetsova.online_shop.catalog.internal;

import com.kuznetsova.online_shop.auth.api.UserApi;
import com.kuznetsova.online_shop.catalog.api.CatalogApi;
import com.kuznetsova.online_shop.catalog.api.ProductInfoDto;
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

    private final CatalogApi catalogApi;
    private final UserApi userApi;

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
            userApi.findByEmail(principal.getName())
                    .ifPresent(user -> model.addAttribute("currentUser", user));
        }

        Page<ProductInfoDto> productPage;

        if (id != null) {
            List<ProductInfoDto> singleProduct = catalogApi.getProductById(id).map(List::of).orElse(List.of());
            productPage = new PageImpl<>(singleProduct);
        } else {
            String searchTitle = (title != null) ? title.trim() : "";
            productPage = catalogApi.searchProducts(searchTitle, categoryId, minPrice, maxPrice, PageRequest.of(page, 20));
        }

        model.addAttribute("productPage", productPage);
        model.addAttribute("categories", catalogApi.getAllCategories());
        return "products/index";
    }
}
