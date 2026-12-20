package com.kuznetsova.online_shop.catalog.api;

import java.math.BigDecimal;

public record ProductInfoDto(Long id, String title, BigDecimal price, int stockQuantity) {}
