package com.example.demo.agent.tools.dto;

public record QueryProductToolRequest(
        String keyword,
        String productCode,
        String status
) {
}
