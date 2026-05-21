package com.example.demo.agent.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {
    @Bean
    WebClient productServiceWebClient(WebClient.Builder builder, ProductServiceProperties properties) {
        return builder.baseUrl(properties.baseUrl()).build();
    }
}
