package com.kuznetsova.online_shop.catalog.internal;

import com.kuznetsova.online_shop.catalog.api.CatalogApi;
import com.kuznetsova.online_shop.catalog.api.ProductInfoDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
class CatalogApiImpl implements CatalogApi {

    private final ProductRepository productRepository;

    @Override
    public Optional<ProductInfoDto> getProductById(Long id) {
        return productRepository.findById(id)
                .map(this::toDto);
    }

    @Override
    public List<ProductInfoDto> getProductsByIds(Collection<Long> ids) {
        return productRepository.findAllById(ids).stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public void reserveStock(Long productId, int quantity) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Товар с ID " + productId + " не найден"));

        if (product.getStockQuantity() < quantity) {
            throw new IllegalStateException("Недостаточно товара '" + product.getTitle() +
                    "' на складе. Доступно: " + product.getStockQuantity());
        }

        product.setStockQuantity(product.getStockQuantity() - quantity);
        productRepository.save(product);
    }

    private ProductInfoDto toDto(Product p) {
        return new ProductInfoDto(p.getId(), p.getTitle(), p.getPrice(), p.getStockQuantity());
    }
}
