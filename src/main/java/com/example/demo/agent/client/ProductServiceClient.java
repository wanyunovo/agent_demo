package com.example.demo.agent.client;

import com.example.demo.agent.client.dto.ProductQueryRequest;
import com.example.demo.agent.client.dto.ProductUpdateClientRequest;
import com.example.demo.product.dto.ProductListResponse;
import com.example.demo.product.dto.ProductResponse;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.util.UriBuilder;

import java.net.URI;
import java.util.function.Function;

@Component
public class ProductServiceClient {
    private final WebClient webClient;

    public ProductServiceClient(WebClient productServiceWebClient) {
        this.webClient = productServiceWebClient;
    }

    public ProductListResponse queryProducts(ProductQueryRequest request) {
        return webClient.get()
                .uri(buildQueryUri(request))
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<ProductListResponse>() {
                })
                .block();
    }

    public ProductResponse getProduct(Long id) {
        return webClient.get()
                .uri("/api/products/{id}", id)
                .retrieve()
                .bodyToMono(ProductResponse.class)
                .block();
    }

    public ProductResponse updateProduct(Long id, ProductUpdateClientRequest request) {
        return webClient.put()
                .uri("/api/products/{id}", id)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ProductResponse.class)
                .block();
    }

    public ProductResponse listProduct(Long id) {
        return updateShelfStatus(id, "list");
    }

    public ProductResponse delistProduct(Long id) {
        return updateShelfStatus(id, "delist");
    }

    private Function<UriBuilder, URI> buildQueryUri(ProductQueryRequest request) {
        return builder -> {
            UriBuilder uriBuilder = builder.path("/api/products");
            if (request.keyword() != null && !request.keyword().isBlank()) {
                uriBuilder.queryParam("keyword", request.keyword());
            }
            if (request.productCode() != null && !request.productCode().isBlank()) {
                uriBuilder.queryParam("productCode", request.productCode());
            }
            if (request.status() != null && !request.status().isBlank()) {
                uriBuilder.queryParam("status", request.status());
            }
            return uriBuilder.build();
        };
    }

    private ProductResponse updateShelfStatus(Long id, String action) {
        return webClient.post()
                .uri("/api/products/{id}/" + action, id)
                .retrieve()
                .bodyToMono(ProductResponse.class)
                .block();
    }
}
