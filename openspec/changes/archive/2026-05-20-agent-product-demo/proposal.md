## Why

当前项目需要快速做出一个可演示的 Agent 调用业务系统 demo：前端对话框通过现有 Spring Cloud Gateway 进入 Agent 服务，Agent 根据用户自然语言调用商品服务工具，并把结果以普通 HTTP 或 SSE 流式方式返回给前端。商品域足够简单，但能覆盖查询、修改、上下架这三类典型业务操作。

## What Changes

- 新增一个最小商品服务设计，包含商品表结构和查询、修改、上下架 HTTP API。
- 新增一个基于 Spring AI 的 Agent 服务设计，Agent 对外提供 chat/SSE 接口，对内通过工具调用商品服务 API。
- 明确端到端调用链路：前端对话框 -> WebSocket/SSE -> Gateway -> Agent 服务 -> 商品工具调用 -> 商品服务 -> 数据库/业务系统。
- 提供可执行的 demo 实现任务，覆盖数据库脚本、DTO、Controller、Service、工具调用客户端和 Agent 编排模块。

## Capabilities

### New Capabilities

- `product-service-demo`: 商品数据库模型和 HTTP API 行为，覆盖查询、修改、上架、下架。
- `spring-ai-agent-demo`: Agent 服务行为、流式接口、Spring AI 工具设计，以及调用商品服务 API 的集成流程。

### Modified Capabilities

None.

## Impact

- 影响代码：Spring Boot 商品服务模块、Agent 服务 demo 模块。
- 影响接口：商品 HTTP API、Agent chat/SSE API、Agent 内部工具调用客户端。
- 影响依赖：Spring Web、参数校验、数据访问、MySQL、Spring AI，可选 Gateway/SSE 支持。
- 影响系统：商品数据库表，以及现有 Spring Cloud Gateway 的路由和 SSE 转发假设。
