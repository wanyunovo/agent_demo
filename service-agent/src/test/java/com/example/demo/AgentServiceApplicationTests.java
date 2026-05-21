package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.cloud.nacos.discovery.enabled=false",
        "demo.agent.model-enabled=false",
        "demo.product-service.url=http://localhost:8081"
})
class AgentServiceApplicationTests {
    @Test
    void contextLoads() {
    }
}
