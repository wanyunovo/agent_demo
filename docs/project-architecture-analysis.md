# Agent 商品 Demo 微服务架构分析文档

## 1. 项目定位

本项目用于验证“前端对话框 -> Agent 服务 -> 商品服务 -> 数据库/业务系统”的链路。当前结构已经从单体 Spring Boot 应用拆分为标准 Maven 父子模块：

```text
demo
├── pom.xml
├── service-agent
└── service-product
```

`service-agent` 和 `service-product` 都是独立 Spring Boot 微服务。Agent 不直接访问商品 Mapper 或数据库，而是通过 OpenFeign 调用商品服务 HTTP API。

## 2. 总体架构

```mermaid
flowchart TD
    Frontend["前端对话框 / API 调试工具"]
    Gateway["Spring Cloud Gateway\n可选，当前未实现模块"]
    Nacos["Nacos\n服务注册发现"]
    QwenIntent["阿里千问\n意图识别"]
    QwenSummary["阿里千问\n结果总结"]
    DB["MySQL\ndemo.product"]

    subgraph AgentService["service-agent 微服务"]
        AgentAPI["AgentController\n/api/agent/**"]
        AgentCore["ProductAgentService\nAgent 编排"]
        Action["结构化动作\nQwenAction"]
        Dispatcher{"switch(action)\n选择工具"}
        Tools["ProductTools\n商品工具封装"]
        FeignClient["ProductServiceClient\nOpenFeign"]
    end

    subgraph ProductServiceBoundary["service-product 微服务"]
        ProductAPI["ProductController\n/api/products/**"]
        ProductService["ProductServiceImpl\n业务层"]
        Mapper["ProductMapper\nMyBatis"]
    end

    Frontend -->|"HTTP / SSE"| Gateway
    Gateway -->|"路由 /api/agent/**"| AgentAPI
    Gateway -->|"路由 /api/products/**"| ProductAPI
    Frontend -. "本地也可直连" .-> AgentAPI

    AgentService -->|"注册"| Nacos
    ProductServiceBoundary -->|"注册"| Nacos
    FeignClient -->|"通过 service-product 服务名发现"| Nacos

    AgentAPI --> AgentCore
    AgentCore -->|"1. 用户消息做意图识别"| QwenIntent
    QwenIntent -->|"2. 返回 action/id/productCode/参数"| Action
    Action -->|"3. 交给 Agent 编排器"| AgentCore
    AgentCore -->|"4. Java switch(actionName)"| Dispatcher
    Dispatcher -->|"5. 执行本地工具方法"| Tools
    Tools --> FeignClient
    FeignClient -->|"6. HTTP 调用商品 API"| ProductAPI

    ProductAPI --> ProductService
    ProductService --> Mapper
    Mapper --> DB
    FeignClient -->|"7. 返回商品结果"| Tools
    Tools -->|"8. 工具结果返回 Agent"| AgentCore
    AgentCore -->|"9. 工具结果交给模型总结"| QwenSummary
    QwenSummary -->|"10. 最终答案"| AgentCore

    AgentCore -. "禁止直接访问" .-> Mapper
    AgentCore -. "禁止直接访问" .-> DB
```

## 3. 技术方案

| 分类 | 技术 | 作用 |
| --- | --- | --- |
| 运行框架 | Spring Boot 3.5.14 | 两个微服务的启动和自动配置 |
| 微服务版本管理 | Spring Cloud 2025.0.0 | OpenFeign 等 Spring Cloud 组件 |
| 注册发现 | Spring Cloud Alibaba Nacos 2025.0.0.0 | `service-agent`、`service-product` 注册发现 |
| 服务调用 | Spring Cloud OpenFeign | Agent 调用商品服务 |
| JDK | Java 17 | 编译和运行版本 |
| 构建工具 | Maven 多模块 | 父工程统一管理两个微服务 |
| Web MVC | spring-boot-starter-web | REST API 和 SSE |
| 参数校验 | spring-boot-starter-validation | 请求参数校验 |
| 持久层 | MyBatis Spring Boot 3.0.4 | 商品服务 Mapper + XML SQL |
| 数据库 | MySQL | 商品服务业务数据 |
| 大模型 HTTP | WebClient | Agent 调用阿里千问 OpenAI 兼容接口 |
| 大模型 | 阿里千问 DashScope OpenAI 兼容接口 | 意图识别和结果总结 |

当前项目不是 Spring AI 原生 function calling/tool calling。它实现的是简化版 function calling 机制：

```text
LLM 输出 QwenAction JSON
-> Java switch(actionName)
-> ProductTools
-> OpenFeign HTTP 调 service-product
-> 工具结果
-> LLM 总结
```

当前项目实现了一个简化版 Agent 工具调用机制，本质上模拟了 function calling 的核心流程，但尚未引入完整 Agent 框架能力，如长短期记忆、多步规划、多工具编排、MCP、RAG、权限确认和标准工具注册机制。

## 4. 代码模块结构

```text
service-product
└── src/main/java/com/example/demo
    ├── ProductServiceApplication.java
    └── product
        ├── controller
        ├── service
        ├── service/impl
        ├── mapper
        ├── entity
        ├── dto
        └── exception

service-agent
└── src/main/java/com/example/demo
    ├── AgentServiceApplication.java
    └── agent
        ├── api
        ├── api/dto
        ├── core
        ├── tools
        ├── client
        ├── client/dto
        ├── model
        └── config
```

`service-product` 是标准 SSM：

```text
ProductController -> ProductServiceImpl -> ProductMapper -> MySQL
```

`service-agent` 是 Agent 编排分层：

```text
AgentController -> ProductAgentService -> ProductTools -> ProductServiceClient(OpenFeign) -> service-product
```

## 5. 配置设计

### service-product

默认端口：`8081`

核心配置：

```properties
spring.application.name=service-product
server.port=8081
spring.datasource.url=jdbc:mysql://localhost:3306/demo?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
spring.datasource.username=root
spring.datasource.password=1234
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver
spring.sql.init.mode=always
mybatis.mapper-locations=classpath*:mapper/**/*.xml
mybatis.configuration.map-underscore-to-camel-case=true
spring.cloud.nacos.discovery.server-addr=${NACOS_SERVER_ADDR:127.0.0.1:8848}
spring.cloud.nacos.discovery.username=nacos
spring.cloud.nacos.discovery.password=123456
```

### service-agent

默认端口：`8082`

核心配置：

```properties
spring.application.name=service-agent
server.port=8082
spring.cloud.nacos.discovery.server-addr=${NACOS_SERVER_ADDR:127.0.0.1:8848}
spring.cloud.nacos.discovery.username=nacos
spring.cloud.nacos.discovery.password=123456
demo.agent.model-enabled=true
demo.agent.sse-timeout-ms=60000
demo.qwen.api-key=${DASHSCOPE_API_KEY}
demo.qwen.base-url=https://dashscope.aliyuncs.com/compatible-mode/v1
demo.qwen.model=qwen3.6-plus
demo.product-service.url=
```

默认情况下，`demo.product-service.url` 为空，OpenFeign 通过 Nacos 使用 `service-product` 服务名发现商品服务。

本地不启动 Nacos 时，可以用固定 URL 兜底：

```properties
spring.cloud.nacos.discovery.enabled=false
demo.product-service.url=http://localhost:8081
```

## 6. 数据库设计

当前 demo 只有一张业务表：`product`。

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | 主键，自增 | 商品 ID |
| product_code | VARCHAR(64) | 非空，唯一 | 商品编码 |
| name | VARCHAR(128) | 非空 | 商品名称 |
| description | VARCHAR(512) | 可空 | 商品描述 |
| price | DECIMAL(10, 2) | 非空 | 商品价格 |
| stock_quantity | INT | 非空，默认 0 | 库存数量 |
| status | VARCHAR(16) | 非空，默认 `OFF_SHELF` | 上下架状态 |
| created_at | TIMESTAMP | 非空，默认当前时间 | 创建时间 |
| updated_at | TIMESTAMP | 非空，默认当前时间 | 更新时间 |

初始化数据：

| 编码 | 名称 | 状态 |
| --- | --- | --- |
| P1001 | 演示手机 | ON_SHELF |
| P1002 | 演示耳机 | OFF_SHELF |
| P1003 | 演示键盘 | ON_SHELF |

## 7. 商品接口设计

商品接口由 `service-product` 提供，统一前缀 `/api/products`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/products` | 查询商品列表 |
| GET | `/api/products/{id}` | 查询商品详情 |
| PUT | `/api/products/{id}` | 修改商品 |
| POST | `/api/products/{id}/list` | 上架商品 |
| POST | `/api/products/{id}/delist` | 下架商品 |

查询参数：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| keyword | 否 | 商品名/商品编码模糊搜索 |
| productCode | 否 | 商品编码精确查询 |
| status | 否 | `ON_SHELF` 或 `OFF_SHELF` |
| page | 否 | 页码，默认 1 |
| size | 否 | 每页数量，默认 20，最大 100 |

商品不存在时返回 HTTP 404：

```json
{
  "message": "商品不存在: 1"
}
```

## 8. 商品业务逻辑设计

核心类：`ProductServiceImpl`。

查询流程：

```mermaid
sequenceDiagram
    participant C as ProductController
    participant S as ProductServiceImpl
    participant M as ProductMapper
    participant D as MySQL

    C->>S: search(keyword, productCode, status, page, size)
    S->>S: 归一化 page 和 size
    S->>M: search(...)
    M->>D: SELECT ... LIMIT/OFFSET
    S->>M: count(...)
    M->>D: SELECT COUNT(*)
    S-->>C: ProductListResponse
```

修改、上架、下架流程：

```text
检查商品存在
-> 执行 update 或 updateStatus
-> 重新查询最新商品
-> 返回 ProductResponse
```

这些写操作都在 `@Transactional` 事务内执行。

## 9. Agent 接口设计

Agent 接口由 `service-agent` 提供，统一前缀 `/api/agent`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/agent/chat` | 普通非流式对话 |
| POST | `/api/agent/chat/stream` | SSE 流式对话 |

SSE 事件类型：

| event | data | 说明 |
| --- | --- | --- |
| message | `{ "delta": "..." }` | 过程消息 |
| tool_call | `{ "tool": "...", "arguments": {...} }` | 工具调用信息 |
| done | `{ "answer": "..." }` | 最终答案 |
| error | `{ "message": "..." }` | 错误信息 |

当前 SSE 是步骤级事件流，不是模型 token 级流式。

## 10. Agent 业务设计

核心类：`ProductAgentService`。

```mermaid
sequenceDiagram
    participant U as User
    participant A as AgentController
    participant Core as ProductAgentService
    participant Q as QwenModelClient
    participant T as ProductTools
    participant F as ProductServiceClient(OpenFeign)
    participant P as service-product

    U->>A: /api/agent/chat
    A->>Core: chat(request)
    Core->>Q: classifyProductAction(message)
    Q-->>Core: QwenAction
    Core->>Core: switch(actionName)
    Core->>T: 调用商品工具
    T->>F: 调用 Feign client
    F->>P: HTTP /api/products/**
    P-->>F: 商品结果
    F-->>T: ProductResponse/ProductListResponse
    T-->>Core: 工具结果
    Core->>Q: summarizeToolResult(message, toolResult)
    Q-->>Core: 中文答案
    Core-->>A: AgentRunResult
```

支持的 `QwenAction.action`：

| action | 工具方法 | 商品服务调用 |
| --- | --- | --- |
| query_products | `queryProducts` | `GET /api/products` |
| get_product | `getProduct` | `GET /api/products/{id}` |
| update_product | `updateProduct` | `PUT /api/products/{id}` |
| list_product | `listProduct` | `POST /api/products/{id}/list` |
| delist_product | `delistProduct` | `POST /api/products/{id}/delist` |
| unsupported | 无 | 返回 demo 范围提示 |

写操作要求能解析到商品 `id` 或 `productCode`。如果只有 `productCode`，Agent 会先查询商品拿到 id，再执行写操作。

## 11. Nacos 和 OpenFeign

两个服务都配置 Nacos Discovery：

```text
service-product -> 注册为 service-product
service-agent   -> 注册为 service-agent
```

`service-agent` 中的商品客户端是 OpenFeign：

```java
@FeignClient(name = "service-product", path = "/api/products", url = "${demo.product-service.url:}")
public interface ProductServiceClient {
    ...
}
```

当 `demo.product-service.url` 为空时，Feign 使用服务名 `service-product` 走服务发现。当它被设置为 `http://localhost:8081` 时，可绕过 Nacos 做本地直连验证。

## 12. Gateway 设计

当前没有新增 Gateway 模块。后续接入 Spring Cloud Gateway 时建议路由：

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

SSE 路由必须避免缓冲 `text/event-stream`。

## 13. 本地运行

准备：

- MySQL 已创建 `demo` 数据库。
- 如使用 Nacos，启动 Nacos 并确认地址为 `127.0.0.1:8848`，或设置 `NACOS_SERVER_ADDR`。
- 如启用千问，设置环境变量 `DASHSCOPE_API_KEY`。

使用 Nacos：

```powershell
mvn -pl service-product spring-boot:run
mvn -pl service-agent spring-boot:run
```

不使用 Nacos，本地直连：

```powershell
mvn -pl service-product spring-boot:run "-Dspring-boot.run.arguments=--spring.cloud.nacos.discovery.enabled=false"
mvn -pl service-agent spring-boot:run "-Dspring-boot.run.arguments=--spring.cloud.nacos.discovery.enabled=false --demo.product-service.url=http://localhost:8081"
```

验证路径：

```http
GET  http://localhost:8081/api/products?status=ON_SHELF
POST http://localhost:8082/api/agent/chat
POST http://localhost:8082/api/agent/chat/stream
```

完整请求见 `docs/demo-requests.http`。

## 14. 当前限制

| 类型 | 当前情况 |
| --- | --- |
| Gateway | 只保留路由设计，未实现独立 Gateway 模块 |
| Nacos | 已配置服务发现，但本地是否可注册取决于是否启动 Nacos |
| Agent 框架 | 是简化版 Agent 工具调用机制，模拟 function calling 核心流程，不是 Spring AI 原生 tool calling |
| 上下文管理 | 只做内存追加记录，未实现长短期记忆，也未把历史消息传给千问 |
| 规划能力 | 未实现多步规划、任务拆解、反思或复杂工作流 |
| 工具体系 | 未实现标准工具注册、多工具动态编排或 MCP 集成 |
| RAG | 未接入知识库、向量检索或外部文档增强 |
| SSE | 步骤级事件流，不是 token 级真流式 |
| 安全控制 | 没有鉴权、审计、权限确认或写操作二次确认 |
| DTO 复用 | Agent 内维护商品客户端 DTO，暂未抽公共 API 模块 |

## 15. 结论

当前项目已经从单体 demo 演进为标准微服务 demo：

- `service-product` 独立负责商品业务和数据库。
- `service-agent` 独立负责自然语言入口、意图识别、工具编排和结果总结。
- 两个服务通过 OpenFeign + Nacos 服务名通信。
- Agent 与商品服务的边界清晰：Agent 不访问商品 Mapper 和数据库。
