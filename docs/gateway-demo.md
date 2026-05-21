# Agent Product Demo Gateway Notes

## Route Design

The project now runs as two independent Spring Boot microservices:

- `service-agent`: default port `8082`, routes `/api/agent/**`
- `service-product`: default port `8081`, routes `/api/products/**`

In a Spring Cloud Gateway environment, keep these route boundaries:

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: service-agent
          uri: lb://service-agent
          predicates:
            - Path=/api/agent/**
        - id: service-product
          uri: lb://service-product
          predicates:
            - Path=/api/products/**
```

## Service Discovery

Both services are configured to register with Nacos:

```properties
spring.cloud.nacos.discovery.server-addr=${NACOS_SERVER_ADDR:127.0.0.1:8848}
spring.cloud.nacos.discovery.username=nacos
spring.cloud.nacos.discovery.password=123456
```

`service-agent` calls `service-product` through OpenFeign using the service name `service-product`. For local verification without Nacos, set:

```properties
spring.cloud.nacos.discovery.enabled=false
demo.product-service.url=http://localhost:8081
```

## SSE

`POST /api/agent/chat/stream` returns `text/event-stream`.

Gateway and any proxy in front of it must avoid buffering this response type. Verify this early by checking that `message`, `tool_call`, and `done` events arrive incrementally.
