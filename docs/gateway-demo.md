# Agent Product Demo Gateway Notes

## Route Design

The demo keeps product APIs and Agent APIs in one Spring Boot app for fast local verification. In a Spring Cloud environment, keep these route boundaries:

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: agent-service
          uri: lb://agent-service
          predicates:
            - Path=/api/agent/**
        - id: product-service
          uri: lb://product-service
          predicates:
            - Path=/api/products/**
```

## SSE

`POST /api/agent/chat/stream` returns `text/event-stream`.

Gateway and any proxy in front of it must avoid buffering this response type. Verify this early by checking that `message`, `tool_call`, and `done` events arrive incrementally.
