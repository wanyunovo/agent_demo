package com.example.demo.agent.client.dto;

public record ProductQueryRequest(
        String keyword,
        String productCode,
        String status
) {
}
