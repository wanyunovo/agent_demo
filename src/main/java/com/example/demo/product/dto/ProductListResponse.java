package com.example.demo.product.dto;

import java.util.List;

public record ProductListResponse(
        List<ProductResponse> items,
        int page,
        int size,
        int total
) {
}
