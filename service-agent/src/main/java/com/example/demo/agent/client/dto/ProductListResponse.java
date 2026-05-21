package com.example.demo.agent.client.dto;

import java.util.List;

public record ProductListResponse(
        List<ProductResponse> items,
        int page,
        int size,
        int total
) {
}
