## Why

当前 demo 已经具备商品服务和 Agent 服务能力，但后端结构仍偏向快速原型：商品数据访问直接使用 `JdbcClient`，领域包内混合 Controller、Service、Repository、DTO，后续扩展微服务、排查问题和接入团队规范都会变困难。需要重构为标准 SSM 分层，让 Controller、Service、Mapper、Model/DTO 职责清晰，并保持现有接口行为不变。

## What Changes

- 将商品服务重构为标准 SSM 分层：Controller -> Service -> Mapper -> 数据库。
- 引入 MyBatis/MyBatis Spring Boot Starter，使用 Mapper 接口和 XML 或注解 SQL 取代当前 `JdbcClient` Repository。
- 统一后端包结构，明确 controller、service、mapper、model/entity、dto、config、agent 等模块边界。
- 保持现有商品 HTTP API、Agent HTTP/SSE API、数据库表结构和演示数据兼容。
- 移除或废弃当前商品 `ProductRepository` 直连 JDBC 的实现。

## Capabilities

### New Capabilities

- `ssm-architecture`: 后端标准 SSM 分层架构规范，覆盖包结构、依赖、Mapper、Service、Controller 和配置边界。

### Modified Capabilities

- `product-service-demo`: 商品服务的数据访问和模块结构改为 SSM 分层，但对外 API 行为保持不变。
- `spring-ai-agent-demo`: Agent 服务调用商品能力时适配新的 SSM 商品服务结构，但对外 Agent API 行为保持不变。

## Impact

- 影响代码：商品 Controller、Service、Repository/Mapper、DTO/Model 包结构，Agent 调用商品服务相关客户端和引用路径。
- 影响依赖：新增 MyBatis Spring Boot Starter；可能移除对直接 JDBC Repository 的依赖使用。
- 影响配置：新增 MyBatis mapper XML 扫描路径、驼峰映射等配置。
- 影响测试：需要重新验证商品 API、Agent chat、Agent SSE、OpenSpec demo 请求。
