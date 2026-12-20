package com.kuznetsova.online_shop.catalog.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CatalogApi {
    Optional<ProductInfoDto> getProductById(Long id);
    List<ProductInfoDto> getProductsByIds(Collection<Long> ids);
    void reserveStock(Long productId, int quantity);
}
