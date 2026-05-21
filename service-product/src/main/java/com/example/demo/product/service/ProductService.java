package com.example.demo.product.service;

import com.example.demo.product.dto.ProductListResponse;
import com.example.demo.product.dto.ProductResponse;
import com.example.demo.product.dto.ProductUpdateRequest;
import com.example.demo.product.entity.ProductStatus;

public interface ProductService {
    ProductListResponse search(String keyword, String productCode, ProductStatus status, int page, int size);

    ProductResponse get(Long id);

    ProductResponse update(Long id, ProductUpdateRequest request);

    ProductResponse list(Long id);

    ProductResponse delist(Long id);
}
