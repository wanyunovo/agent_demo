package com.example.demo.agent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo.agent")
public record AgentProperties(
        boolean modelEnabled,
        long sseTimeoutMs
) {
}
