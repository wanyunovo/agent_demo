package com.example.demo.agent.tools.dto;

import java.math.BigDecimal;

public record UpdateProductToolRequest(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity
) {
}
