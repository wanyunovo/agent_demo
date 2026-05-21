## 1. Maven 父子模块结构

- [x] 1.1 将根 `pom.xml` 调整为父工程，配置 `packaging=pom`、`modules` 和公共版本属性。
- [x] 1.2 在父工程中增加 Spring Cloud、Spring Cloud Alibaba、MyBatis、MySQL、测试等 dependency management。
- [x] 1.3 创建 `service-product/pom.xml`，声明 Web、Validation、JDBC、MyBatis、MySQL、Nacos Discovery、测试依赖。
- [x] 1.4 创建 `service-agent/pom.xml`，声明 Web、Validation、WebFlux 或 HTTP 客户端基础、OpenFeign、Nacos Discovery、测试依赖。
- [x] 1.5 确认根工程执行 `mvn test` 时能识别并构建两个子模块。

## 2. 商品服务模块迁移

- [x] 2.1 创建 `service-product` 标准源码目录和独立 Spring Boot 启动类。
- [x] 2.2 将商品 controller、service、service.impl、mapper、entity、dto、exception 代码迁移到 `service-product`。
- [x] 2.3 将 `ProductMapper.xml`、`schema.sql`、`data.sql` 迁移到 `service-product/src/main/resources`。
- [x] 2.4 为 `service-product` 添加独立应用配置，包含服务名、端口、MySQL、MyBatis、SQL 初始化和 Nacos Discovery。
- [x] 2.5 验证 `service-product` 可独立启动并调用 `/api/products/**` 商品接口。

## 3. Agent 服务模块迁移

- [x] 3.1 创建 `service-agent` 标准源码目录和独立 Spring Boot 启动类。
- [x] 3.2 将 Agent api、core、tools、client、model、config、dto 代码迁移到 `service-agent`。
- [x] 3.3 为 `service-agent` 添加独立应用配置，包含服务名、端口、Nacos Discovery、OpenFeign、SSE 超时和千问配置。
- [x] 3.4 确认 Agent 模块不依赖 `service-product` 的 Mapper、Entity 或数据库配置。
- [x] 3.5 保留 `demo.agent.model-enabled=false` 兜底能力，便于无模型 API 时本地验证工具调用流程。

## 4. OpenFeign 商品客户端

- [x] 4.1 用 `@FeignClient(name = "service-product", path = "/api/products")` 重建 Agent 商品客户端。
- [x] 4.2 将查询、详情、修改、上架、下架方法映射到现有商品 HTTP API。
- [x] 4.3 调整 `ProductTools` 以调用新的 Feign 商品客户端。
- [x] 4.4 移除或停用 Agent 中旧的固定 base-url `WebClient` 商品客户端配置。
- [x] 4.5 验证 Agent 工具调用实际经过 OpenFeign 访问 `service-product`。

## 5. Nacos 与本地运行

- [x] 5.1 为两个服务配置 `spring.cloud.nacos.discovery.server-addr`。
- [x] 5.2 在文档中说明本地启动顺序：MySQL、Nacos、`service-product`、`service-agent`。
- [x] 5.3 如实现 local profile，配置无 Nacos 时的固定 URL 兜底调用方案。
- [x] 5.4 验证两个服务启动后可在 Nacos 中看到 `service-product` 和 `service-agent`。

## 6. 兼容性与文档

- [x] 6.1 更新 `docs/demo-requests.http`，区分商品服务端口和 Agent 服务端口。
- [x] 6.2 更新项目架构分析文档，体现父子模块、Nacos、OpenFeign 和两个独立 Spring Boot 服务。
- [x] 6.3 更新 Gateway 说明，保留 `/api/agent/**` 和 `/api/products/**` 路由边界。
- [x] 6.4 检查 OpenSpec 正式规格中旧的单体或 WebClient 表述是否需要在归档时同步修正。

## 7. 验证

- [x] 7.1 运行根工程 `mvn test`，确认两个模块编译和测试通过。
- [x] 7.2 启动 `service-product`，验证商品查询、详情、修改、上架、下架接口。
- [x] 7.3 启动 `service-agent`，验证 `/api/agent/chat` 可以通过 Feign 调用商品服务。
- [x] 7.4 验证 `/api/agent/chat/stream` 返回 `message`、`tool_call`、`done` 或 `error` SSE 事件。
- [x] 7.5 验证 `service-agent` 停止直接访问商品 Mapper 或数据库。
