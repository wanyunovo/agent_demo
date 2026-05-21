package com.example.demo.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo.qwen")
public record QwenProperties(
        String apiKey,
        String baseUrl,
        String model
) {
}
