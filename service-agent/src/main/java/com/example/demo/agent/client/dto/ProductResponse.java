package com.example.demo.agent.client.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long id,
        String productCode,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity,
        String status,
        LocalDateTime updatedAt
) {
}
