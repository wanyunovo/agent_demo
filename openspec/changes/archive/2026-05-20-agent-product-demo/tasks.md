## 1. 项目基础配置

- [x] 1.1 添加 Web API、参数校验、数据访问、MySQL、WebClient、Spring AI 所需依赖。
- [x] 1.2 添加数据库连接、商品服务地址、模型供应商、SSE 响应相关配置。
- [x] 1.3 创建商品服务和 Agent 服务所需的包结构。

## 2. 商品数据库与商品服务

- [x] 2.1 添加商品表 DDL，字段包含 id、商品编码、商品名称、商品描述、价格、库存数量、上下架状态、创建时间、更新时间。
- [x] 2.2 添加多条 demo 商品初始化数据，覆盖 `ON_SHELF` 和 `OFF_SHELF` 状态。
- [x] 2.3 实现商品实体/模型、状态枚举、Repository 或 Mapper、请求 DTO、响应 DTO。
- [x] 2.4 实现商品查询服务，支持按 keyword、productCode、status 过滤，并支持按 id 查询。
- [x] 2.5 实现商品修改服务，并校验可编辑字段。
- [x] 2.6 实现商品上架和下架服务方法。
- [x] 2.7 暴露 `/api/products` 下的查询、详情、修改、上架、下架 REST 接口。

## 3. Agent 服务核心模块

- [x] 3.1 添加 Agent API DTO，包括对话请求、对话响应、流式事件。
- [x] 3.2 实现 `ProductServiceClient`，通过 HTTP 调用商品服务 API。
- [x] 3.3 实现 Spring AI 商品工具，覆盖查询、详情、修改、上架、下架。
- [x] 3.4 实现 Agent 提示词构造，限制 demo 只处理商品操作，并要求写操作提供明确商品身份。
- [x] 3.5 实现 `ProductAgentService`，使用 Spring AI `ChatClient` 和已注册的商品工具完成编排。

## 4. Agent API 与流式输出

- [x] 4.1 暴露 `POST /api/agent/chat`，用于普通非流式 Agent 响应。
- [x] 4.2 暴露 `POST /api/agent/chat/stream`，返回 `text/event-stream` SSE 输出。
- [x] 4.3 输出模型文本、工具调用进度、错误、完成等流式事件。
- [x] 4.4 处理商品服务客户端错误，并返回用户可理解的 Agent 响应。

## 5. Gateway 与 demo 验证

- [x] 5.1 文档化或添加 Spring Cloud Gateway 对 `/api/agent/**` 和 `/api/products/**` 的路由。
- [x] 5.2 使用示例 HTTP 请求验证商品查询、修改、上架、下架 API。
- [x] 5.3 验证 Agent 对话可以查询商品，并用中文总结结果。
- [x] 5.4 验证在提供商品 id 或商品编码时，Agent 可以修改、上架、下架商品。
- [x] 5.5 验证 SSE 响应可以通过 Gateway 增量转发且不被缓冲。
