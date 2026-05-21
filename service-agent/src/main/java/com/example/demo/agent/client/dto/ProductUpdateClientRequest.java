package com.example.demo.agent.client.dto;

import java.math.BigDecimal;

public record ProductUpdateClientRequest(
        String name,
        String description,
        BigDecimal price,
        Integer stockQuantity
) {
}
