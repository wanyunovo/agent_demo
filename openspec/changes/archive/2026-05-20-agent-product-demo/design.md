## Context

目标 demo 的总体链路如下：

```text
前端对话框
  -> WebSocket / SSE
Spring Cloud Gateway
  -> HTTP / SSE
Agent 服务
  -> 工具调用 HTTP 请求
商品服务
  -> 数据库 / 业务系统
```

当前仓库是一个较小的 Spring Boot 项目，使用 Java 17，目前没有已有业务模块。这个 demo 应保持商品域足够简单，优先打通一条可以演示的纵向链路，避免引入会拖慢交付的额外表和基础设施。

## Goals / Non-Goals

**Goals:**

- 给出最小商品数据库设计。
- 定义商品服务的查询、修改、上架、下架 API。
- 定义 Agent 服务的普通对话 API 和 SSE 流式 API。
- 设计可落地的 Spring AI Agent 模块，包括工具和 HTTP 客户端。
- 保持架构与现有 Spring Cloud Gateway 和微服务布局兼容。

**Non-Goals:**

- 不构建生产级库存、订单、审批、审计系统。
- 不在本 demo 中实现认证、鉴权、限流、分布式链路追踪。
- 除非后续业务明确需要，不增加多张商品相关表。
- 不实现完整前端 UI，只定义前端对话框需要调用的 API 合同。

## Decisions

### Database

使用单张表：

```sql
CREATE TABLE product (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  product_code VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(128) NOT NULL,
  description VARCHAR(512),
  price DECIMAL(10, 2) NOT NULL,
  stock_quantity INT NOT NULL DEFAULT 0,
  status VARCHAR(16) NOT NULL DEFAULT 'OFF_SHELF',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

理由：单表足够覆盖 demo 的所有操作。`status` 使用简单字符串枚举，取值为 `ON_SHELF` 和 `OFF_SHELF`。`product_code` 用于让 Agent 可以根据更稳定的业务编号定位商品。

备选方案：单独增加状态历史表或库存表。拒绝原因是会增加 demo 复杂度，但不能明显改善当前演示链路。

### Product service APIs

商品服务 REST 接口统一放在 `/api/products` 下：

```text
GET    /api/products
GET    /api/products/{id}
PUT    /api/products/{id}
POST   /api/products/{id}/list
POST   /api/products/{id}/delist
```

列表查询参数：

```text
keyword       可选，匹配商品名称或商品编码
status        可选，ON_SHELF 或 OFF_SHELF
productCode   可选，精确匹配商品编码
page          可选，默认 1
size          可选，默认 20
```

修改请求体：

```json
{
  "name": "演示手机",
  "description": "更新后的商品描述",
  "price": 1999.00,
  "stockQuantity": 100
}
```

响应 DTO：

```json
{
  "id": 1,
  "productCode": "P1001",
  "name": "演示手机",
  "description": "更新后的商品描述",
  "price": 1999.00,
  "stockQuantity": 100,
  "status": "ON_SHELF",
  "updatedAt": "2026-05-20T15:00:00"
}
```

理由：REST 接口容易映射到 Spring MVC Controller，也方便 Agent 工具使用结构化参数调用。

### Agent service APIs

Agent 接口统一放在 `/api/agent` 下：

```text
POST /api/agent/chat
POST /api/agent/chat/stream
```

普通对话请求：

```json
{
  "conversationId": "demo-001",
  "message": "帮我查询上架的商品"
}
```

普通对话响应：

```json
{
  "conversationId": "demo-001",
  "answer": "当前上架商品有..."
}
```

流式接口返回 `text/event-stream`：

```text
event: message
data: {"delta":"正在查询商品..."}

event: tool_call
data: {"tool":"queryProducts","arguments":{"status":"ON_SHELF"}}

event: done
data: {"answer":"当前上架商品有..."}
```

理由：普通 HTTP 对话便于接口测试和简单客户端接入；SSE 比 WebSocket 更适合单向 Agent 输出流，且在 Gateway 禁止缓冲后更容易稳定转发。

### Agent service modules

建议包结构：

```text
com.example.demo.agent
  api
    AgentController
    dto.AgentChatRequest
    dto.AgentChatResponse
    dto.AgentStreamEvent
  core
    ProductAgentService
    AgentPromptFactory
    AgentConversationService
  tools
    ProductTools
    dto.QueryProductToolRequest
    dto.UpdateProductToolRequest
    dto.ShelfProductToolRequest
  client
    ProductServiceClient
    dto.ProductResponse
    dto.ProductQueryRequest
    dto.ProductUpdateRequest
  config
    SpringAiConfig
    ProductToolConfig
    WebClientConfig
```

`ProductAgentService` 负责 Agent 编排，并使用 Spring AI `ChatClient` 注册工具回调。`ProductTools` 暴露给 Spring AI 调用的方法。`ProductServiceClient` 隐藏商品服务 HTTP 调用细节，可以基于 `WebClient` 实现。

工具能力：

```text
queryProducts(keyword, productCode, status)
getProduct(id)
updateProduct(id, name, description, price, stockQuantity)
listProduct(id)
delistProduct(id)
```

系统提示词约束：

- demo Agent 只处理商品查询、修改、上架、下架。
- 对写操作，Agent 必须先获得明确的商品 id 或商品编码，再调用工具。
- Agent 必须用中文总结工具调用结果，方便前端演示。
- 如果工具调用失败，Agent 必须返回可理解的业务错误说明。

### Gateway routing

Gateway 路由可按以下方式设计：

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

对于 SSE，Gateway 和前置代理层必须避免缓冲 `text/event-stream`。

## Risks / Trade-offs

- [Risk] Spring AI 和模型供应商配置可能拖慢 demo 搭建 -> Mitigation: 将模型配置隔离在 `SpringAiConfig`，并保证商品工具可以脱离模型单独测试。
- [Risk] Agent 可能从含糊的自然语言中直接执行写操作 -> Mitigation: `updateProduct`、`listProduct`、`delistProduct` 必须要求明确 id 或商品编码。
- [Risk] SSE 可能被 Gateway 或代理层缓冲 -> Mitigation: 尽早通过 Gateway 测试 `/api/agent/chat/stream`。
- [Risk] 单表商品模型不适合生产 -> Mitigation: 明确标注为 demo 范围，后续再扩展审计、库存等表。

## Migration Plan

1. 增加商品表 DDL 和 demo 商品初始化数据。
2. 实现商品服务 API，并用 HTTP 请求验证。
3. 先实现 Agent 服务普通对话接口骨架。
4. 注册 Spring AI 商品工具，并连接到商品服务 API。
5. 增加 SSE 流式响应支持。
6. 增加或文档化 Gateway 对 `/api/agent/**` 和 `/api/products/**` 的路由。
7. 从前端对话框或 HTTP 客户端执行端到端 demo。

demo 回滚方式很简单：移除新增路由/服务代码，并删除 `product` 表。

## Open Questions

- demo 使用哪个模型供应商和凭证配置？
- 商品服务和 Agent 服务在 demo 中是否放在当前单仓库，还是拆成多个 Spring Boot 应用？
- 前端最终只使用 SSE，还是保留 WebSocket 和 SSE 两种接入方式？
