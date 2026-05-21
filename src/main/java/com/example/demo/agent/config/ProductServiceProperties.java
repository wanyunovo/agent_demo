package com.example.demo.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo.product-service")
public record ProductServiceProperties(String baseUrl) {
}
