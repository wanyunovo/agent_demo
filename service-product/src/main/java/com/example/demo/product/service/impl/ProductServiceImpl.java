package com.example.demo.product.service.impl;

import com.example.demo.product.dto.ProductListResponse;
import com.example.demo.product.dto.ProductResponse;
import com.example.demo.product.dto.ProductUpdateRequest;
import com.example.demo.product.entity.ProductEntity;
import com.example.demo.product.entity.ProductStatus;
import com.example.demo.product.exception.ProductNotFoundException;
import com.example.demo.product.mapper.ProductMapper;
import com.example.demo.product.service.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductServiceImpl implements ProductService {
    private final ProductMapper productMapper;

    public ProductServiceImpl(ProductMapper productMapper) {
        this.productMapper = productMapper;
    }

    @Override
    public ProductListResponse search(String keyword, String productCode, ProductStatus status, int page, int size) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.min(Math.max(size, 1), 100);
        int offset = (normalizedPage - 1) * normalizedSize;
        List<ProductResponse> items = productMapper.search(keyword, productCode, status, normalizedSize, offset)
                .stream()
                .map(ProductResponse::from)
                .toList();
        int total = productMapper.count(keyword, productCode, status);
        return new ProductListResponse(items, normalizedPage, normalizedSize, total);
    }

    @Override
    public ProductResponse get(Long id) {
        return productMapper.findById(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, ProductUpdateRequest request) {
        ensureExists(id);
        productMapper.update(id, request.name(), request.description(), request.price(), request.stockQuantity());
        return ProductResponse.from(findEntity(id));
    }

    @Override
    @Transactional
    public ProductResponse list(Long id) {
        return updateStatus(id, ProductStatus.ON_SHELF);
    }

    @Override
    @Transactional
    public ProductResponse delist(Long id) {
        return updateStatus(id, ProductStatus.OFF_SHELF);
    }

    private ProductResponse updateStatus(Long id, ProductStatus status) {
        ensureExists(id);
        productMapper.updateStatus(id, status);
        return ProductResponse.from(findEntity(id));
    }

    private void ensureExists(Long id) {
        if (productMapper.findById(id).isEmpty()) {
            throw new ProductNotFoundException(id);
        }
    }

    private ProductEntity findEntity(Long id) {
        return productMapper.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
