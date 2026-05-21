## Why

当前项目虽然在代码包上区分了 Agent 和商品服务，但运行形态仍是单体 Spring Boot 应用，不利于演示标准微服务架构、服务注册发现和服务间调用边界。

现在需要把 demo 重构为父 Maven 工程下的两个独立 Java 微服务模块：`service-agent` 和 `service-product`，让 Agent 与商品服务具备独立启动、独立配置、通过服务发现和 OpenFeign 通信的基础。

## What Changes

- 将当前单模块 Spring Boot 项目重构为 Maven 父子模块结构。
- 新增 `service-product` 微服务模块，承载商品查询、修改、上下架接口，并保留 SSM 分层架构。
- 新增 `service-agent` 微服务模块，承载 Agent 对话、SSE、意图识别、工具编排和商品服务客户端。
- 引入 Nacos 服务发现配置，使两个微服务可以注册到 Nacos。
- 引入 OpenFeign，使 `service-agent` 通过声明式 HTTP 客户端调用 `service-product` 的商品 API。
- 保持现有商品 API 和 Agent API 的对外路径、请求体、响应体尽量兼容。
- 保留 MyBatis、MySQL、商品单表和现有商品业务逻辑。
- 保留当前千问意图识别 + Java 工具分发 + 结果总结的 Agent 机制，不在本次强制切换到 Spring AI 原生 tool calling。
- **BREAKING**：项目启动方式从单个 Spring Boot 应用变为至少需要启动 `service-product` 和 `service-agent` 两个微服务；如启用服务发现，还需要本地或远程 Nacos。

## Capabilities

### New Capabilities
- `microservice-module-architecture`: 父 Maven 工程、`service-agent`、`service-product` 两个独立 Spring Boot 微服务模块、Nacos 注册发现和 OpenFeign 服务调用结构。

### Modified Capabilities
- `spring-ai-agent-demo`: Agent 服务从同进程 `WebClient` 调用商品 API，调整为通过 OpenFeign 调用 `service-product`，同时保持 Agent API 和工具编排行为兼容。
- `ssm-architecture`: SSM 分层要求需要适配多模块微服务结构，明确 `service-product` 内保留 Controller、Service、Mapper、Entity、DTO 分层，`service-agent` 保持独立 Agent 分层。

## Impact

- Maven 工程结构：根 `pom.xml` 改为父模块，新增 `service-agent/pom.xml` 和 `service-product/pom.xml`。
- 源码路径：商品模块代码迁移到 `service-product/src/main/java`，Agent 模块代码迁移到 `service-agent/src/main/java`。
- 配置文件：两个服务分别维护 `application.properties` 或 `application.yml`，端口、服务名、Nacos、数据库、千问配置独立管理。
- 依赖：新增 Spring Cloud Alibaba Nacos Discovery、Spring Cloud OpenFeign 及 Spring Cloud 版本管理。
- 服务调用：`service-agent` 的商品客户端从当前 `WebClient` base-url 方式切换为 OpenFeign client。
- 运行方式：本地 demo 至少启动 MySQL、`service-product`、`service-agent`；启用服务发现时还需要启动 Nacos。
- 文档：需要更新启动说明、接口测试路径和项目架构分析文档。
