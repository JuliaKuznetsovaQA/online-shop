package com.kuznetsova.online_shop.catalog.internal;

import com.kuznetsova.online_shop.catalog.api.CatalogApi;
import com.kuznetsova.online_shop.catalog.api.CategoryInfoDto;
import com.kuznetsova.online_shop.catalog.api.ProductInfoDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
class HttpCatalogClient implements CatalogApi {

    private final RestClient restClient;

    public HttpCatalogClient(
            @Value("${catalog.service.host:localhost}") String host,
            @Value("${catalog.service.port:8082}") int port,
            @Value("${catalog.service.connect-timeout-ms:1000}") int connectTimeoutMs,
            @Value("${catalog.service.read-timeout-ms:2000}") int readTimeoutMs) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        this.restClient = RestClient.builder()
                .baseUrl("http://" + host + ":" + port)
                .requestFactory(factory)
                .build();
    }

    @Override
    public Optional<ProductInfoDto> getProductById(Long id) {
        try {
            ProductInfoDto dto = restClient.get()
                    .uri("/api/v1/products/{id}", id)
                    .retrieve()
                    .body(ProductInfoDto.class);
            return Optional.ofNullable(dto);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        }
    }

    @Override
    public List<ProductInfoDto> getProductsByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String idsParam = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/v1/products/batch")
                        .queryParam("ids", idsParam)
                        .build())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    @Override
    public Page<ProductInfoDto> searchProducts(String title, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {
        String uri = UriComponentsBuilder.fromPath("/api/v1/products")
                .queryParamIfPresent("title", Optional.ofNullable(title).filter(s -> !s.isBlank()))
                .queryParamIfPresent("categoryId", Optional.ofNullable(categoryId))
                .queryParamIfPresent("minPrice", Optional.ofNullable(minPrice))
                .queryParamIfPresent("maxPrice", Optional.ofNullable(maxPrice))
                .queryParam("page", pageable.getPageNumber())
                .queryParam("size", pageable.getPageSize())
                .toUriString();

        RestPageResponse<ProductInfoDto> response = restClient.get()
                .uri(uri)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        if (response == null) {
            return Page.empty(pageable);
        }
        return new PageImpl<>(response.content(), pageable, response.totalElements());
    }

    @Override
    public void reserveStock(Long productId, int quantity) {
        try {
            restClient.post()
                    .uri("/api/v1/products/{id}/reserve", productId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("quantity", quantity))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new IllegalArgumentException(e.getResponseBodyAsString());
        } catch (HttpClientErrorException.Conflict e) {
            throw new IllegalStateException(e.getResponseBodyAsString());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.CONFLICT) {
                throw new IllegalStateException(e.getResponseBodyAsString());
            }
            throw e;
        }
    }

    @Override
    public List<CategoryInfoDto> getAllCategories() {
        return restClient.get()
                .uri("/api/v1/products/categories")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Вспомогательный DTO для распаковки стандартной страницы Spring Page из JSON
    private record RestPageResponse<T>(List<T> content, long totalElements) {}
}
