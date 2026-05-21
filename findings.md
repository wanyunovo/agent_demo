# 项目分析发现记录

本文件记录项目分析过程中的关键发现，最终会汇总进正式文档。

## 项目结构与技术栈

- 当前项目是单模块 Maven Spring Boot 应用，入口为 `com.example.demo.DemoApplication`。
- 主要源码分为 `product` 和 `agent` 两个业务模块；`product` 已按 SSM 分为 controller、service、service.impl、mapper、entity、dto、exception。
- 构建技术：Java 17、Spring Boot 3.5.14、Maven、MyBatis Spring Boot 3.0.4。
- Web 技术：`spring-boot-starter-web` 提供 MVC REST 接口；`spring-boot-starter-webflux` 主要用于 Agent 侧 `WebClient` 调用外部 HTTP 服务和商品服务。
- 数据库：当前启用 MySQL，连接 `jdbc:mysql://localhost:3306/demo`；仍保留 H2 runtime 依赖，但配置关闭 H2 console。
- SQL 初始化：`spring.sql.init.mode=always`，应用启动时会执行 `schema.sql` 和 `data.sql`。
- Agent 模型：配置为 `demo.agent.model-enabled=true`，通过 DashScope OpenAI 兼容接口访问阿里千问，API Key 来自环境变量 `DASHSCOPE_API_KEY`。
- OpenSpec 正式规格包括 `product-service-demo`、`spring-ai-agent-demo`、`ssm-architecture`。

## 数据库与持久层

- 当前数据库只设计了一张业务表 `product`，符合 demo 快速实现目标，没有额外冗余表。
- `product` 字段包括：`id`、`product_code`、`name`、`description`、`price`、`stock_quantity`、`status`、`created_at`、`updated_at`。
- `product_code` 唯一约束用于商品编码查找和防止重复初始化。
- 初始化数据包含 3 条商品：`P1001` 上架手机、`P1002` 下架耳机、`P1003` 上架键盘。
- MyBatis Mapper 提供 `search`、`count`、`findById`、`update`、`updateStatus` 五类持久层能力。
- 查询支持 keyword 模糊匹配商品名/商品编码、productCode 精确匹配、status 精确匹配，并按 `id DESC` 排序分页。
- 修改接口只更新名称、描述、价格、库存；上下架接口只更新 status，二者都会刷新 `updated_at`。

## 商品接口与业务逻辑

- 商品 REST 入口为 `ProductController`，统一挂载在 `/api/products`。
- 接口包括：商品列表查询、按 id 查询、修改商品、上架商品、下架商品。
- 查询接口支持 `keyword`、`productCode`、`status`、`page`、`size` 参数；Service 会将 page 最小归一为 1，将 size 限制在 1 到 100。
- 商品修改接口使用 `ProductUpdateRequest` 做参数校验：名称必填且最长 128，描述最长 512，价格不小于 0.01，库存不小于 0。
- 对外响应统一使用 DTO：`ProductResponse` 和 `ProductListResponse`；不会把 `ProductEntity` 直接暴露给 Controller 响应。
- `ProductServiceImpl` 是业务逻辑中心，负责分页归一化、存在性检查、事务边界、Entity 到 DTO 转换。
- 修改、上架、下架方法使用 `@Transactional`，流程都是先校验商品存在，再更新，再重新查询并返回最新商品。
- 商品不存在时抛出 `ProductNotFoundException`，Controller 内部 `@ExceptionHandler` 转换为 HTTP 404，响应体为 `{ "message": "商品不存在: <id>" }`。

## Agent 模块设计

- Agent REST 入口为 `AgentController`，统一挂载在 `/api/agent`。
- 非流式接口 `POST /api/agent/chat` 返回 `conversationId` 和最终 `answer`。
- 流式接口 `POST /api/agent/chat/stream` 返回 `text/event-stream`，事件类型包括 `message`、`tool_call`、`done`、`error`。
- Agent 编排核心是 `ProductAgentService`，负责保存对话、识别意图、执行工具、生成最终回答、处理异常。
- Agent 有两种运行模式：`demo.agent.model-enabled=true` 时调用千问；为 false 时使用本地规则兜底。
- 千问模式分两步：先用 `QwenModelClient.classifyProductAction` 将用户消息识别成结构化 `QwenAction`，再执行本地工具，最后用 `summarizeToolResult` 总结工具结果。
- `QwenAction` 支持 action、id、productCode、keyword、status、name、description、price、stockQuantity 字段。
- 工具层 `ProductTools` 不直接访问数据库，只调用 `ProductServiceClient`。
- `ProductServiceClient` 使用 `WebClient` 调用商品 HTTP API，当前 baseUrl 指向本服务 `http://localhost:${server.port}`，保留了未来拆成独立商品服务的边界。
- 当前代码中没有 Spring AI 依赖和 `@Tool` 注解，Agent 是“自定义编排 + 千问 OpenAI 兼容接口 + 本地工具调用”的实现。
- `AgentConversationService` 只在内存中按 conversationId 追加消息，目前没有把历史对话传给千问模型。
- `AgentPromptFactory` 和 `agent.tools.dto` 下的工具请求 DTO 当前未被主链路引用，属于可清理或后续扩展点。
- SSE 当前通过新建线程执行完整 `chat` 后再逐条发送事件；不是模型 token 级真流式，但可以演示前端持续接收 `message`、`tool_call`、`done` 事件。
