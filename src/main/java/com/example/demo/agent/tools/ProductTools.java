package com.example.demo.agent.tools;

import com.example.demo.agent.client.ProductServiceClient;
import com.example.demo.agent.client.dto.ProductQueryRequest;
import com.example.demo.agent.client.dto.ProductUpdateClientRequest;
import com.example.demo.product.dto.ProductListResponse;
import com.example.demo.product.dto.ProductResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class ProductTools {
    private final ProductServiceClient productServiceClient;

    public ProductTools(ProductServiceClient productServiceClient) {
        this.productServiceClient = productServiceClient;
    }

    public ProductListResponse queryProducts(String keyword, String productCode, String status) {
        return productServiceClient.queryProducts(new ProductQueryRequest(keyword, productCode, status));
    }

    public ProductResponse getProduct(Long id) {
        return productServiceClient.getProduct(id);
    }

    public ProductResponse updateProduct(Long id, String name, String description, BigDecimal price, Integer stockQuantity) {
        return productServiceClient.updateProduct(id, new ProductUpdateClientRequest(name, description, price, stockQuantity));
    }

    public ProductResponse listProduct(Long id) {
        return productServiceClient.listProduct(id);
    }

    public ProductResponse delistProduct(Long id) {
        return productServiceClient.delistProduct(id);
    }
}
