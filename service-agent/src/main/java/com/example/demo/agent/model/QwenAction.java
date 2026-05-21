package com.example.demo.agent.model;

import java.math.BigDecimal;

public record QwenAction(
        String action,
        Long id,
        String productCode,
        String keyword,
        String status,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity
) {
}
