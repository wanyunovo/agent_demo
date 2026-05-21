package com.example.demo.agent.client;

import com.example.demo.agent.client.dto.ProductListResponse;
import com.example.demo.agent.client.dto.ProductResponse;
import com.example.demo.agent.client.dto.ProductUpdateClientRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "service-product", path = "/api/products", url = "${demo.product-service.url:}")
public interface ProductServiceClient {
    @GetMapping
    ProductListResponse queryProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String productCode,
            @RequestParam(required = false) String status
    );

    @GetMapping("/{id}")
    ProductResponse getProduct(@PathVariable("id") Long id);

    @PutMapping("/{id}")
    ProductResponse updateProduct(@PathVariable("id") Long id, @RequestBody ProductUpdateClientRequest request);

    @PostMapping("/{id}/list")
    ProductResponse listProduct(@PathVariable("id") Long id);

    @PostMapping("/{id}/delist")
    ProductResponse delistProduct(@PathVariable("id") Long id);
}
