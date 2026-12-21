package com.kuznetsova.online_shop.catalog.api;

import java.math.BigDecimal;

public record ProductInfoDto(
        Long id,
        String title,
        String description,
        BigDecimal price,
        int stockQuantity,
        String categoryName
) {}
