# Agent 商品 Demo 项目架构分析文档

## 1. 项目定位

本项目是一个用于快速验证“前端对话框 -> Agent 服务 -> 商品服务 -> 数据库/业务系统”链路的 Spring Boot demo。

当前实现把商品服务和 Agent 服务放在同一个 Spring Boot 应用中，便于本地快速运行和验证。代码结构上仍然保留了清晰边界：Agent 不直接访问商品 Mapper 或数据库，而是通过 HTTP 客户端调用商品 API。后续如果拆成 Spring Cloud 微服务，可以按现有边界拆分。

## 2. 总体架构

```mermaid
flowchart TD
    Frontend["前端对话框 / API 调试工具"]
    Gateway["Spring Cloud Gateway\n当前 demo 未实际启动"]
    QwenIntent["阿里千问\n意图识别"]
    QwenSummary["阿里千问\n结果总结"]
    DB["MySQL\ndemo.product"]

    subgraph AgentService["Agent 服务边界"]
        AgentAPI["AgentController\n/api/agent/**"]
        AgentCore["ProductAgentService\nAgent 编排"]
        Action["结构化动作\nQwenAction"]
        Dispatcher{"switch(action)\n选择工具"}
        Tools["ProductTools\n商品工具封装"]
        ProductClient["ProductServiceClient\nHTTP Client"]
    end

    subgraph ProductServiceBoundary["商品服务边界"]
        ProductAPI["ProductController\n/api/products/**"]
        ProductService["ProductServiceImpl\n业务层"]
        Mapper["ProductMapper\nMyBatis"]
    end

    Frontend -->|"HTTP / SSE"| Gateway
    Gateway -->|"路由到 Agent API"| AgentAPI
    Frontend -. "本地 demo 可直连" .-> AgentAPI

    AgentAPI --> AgentCore
    AgentCore -->|"1. 发送用户消息做意图识别"| QwenIntent
    QwenIntent -->|"2. 返回 action/id/productCode/参数"| Action
    Action -->|"3. 交给 Agent 编排器处理"| AgentCore
    AgentCore -->|"4. Java switch(actionName)"| Dispatcher
    Dispatcher -->|"5. 执行本地工具方法"| Tools
    Tools --> ProductClient
    ProductClient -->|"6. HTTP 调用商品 API\n不访问 Mapper / 数据库"| ProductAPI

    ProductAPI --> ProductService
    ProductService --> Mapper
    Mapper --> DB
    ProductClient -->|"7. 返回商品工具结果"| Tools
    Tools -->|"8. 工具结果返回 Agent"| AgentCore
    AgentCore -->|"9. 发送工具结果做中文总结"| QwenSummary
    QwenSummary -->|"10. 返回最终答案"| AgentCore

    AgentCore -. "禁止直接访问" .-> Mapper
    AgentCore -. "禁止直接访问" .-> DB
```

当前应用入口是 `com.example.demo.DemoApplication`，通过 `@SpringBootApplication` 启动，并使用 `@ConfigurationPropertiesScan` 扫描配置属性类。

## 3. 技术方案

| 分类 | 技术 | 作用 |
| --- | --- | --- |
| 运行框架 | Spring Boot 3.5.14 | 应用启动、自动配置、Web 容器 |
| JDK | Java 17 | 项目编译和运行版本 |
| 构建工具 | Maven | 依赖管理、打包、测试 |
| Web MVC | spring-boot-starter-web | 提供 REST API 和 SSE 接口 |
| 参数校验 | spring-boot-starter-validation | 校验商品修改请求、Agent 消息 |
| 持久层 | MyBatis Spring Boot 3.0.4 | Mapper 接口 + XML SQL |
| 数据库 | MySQL | 当前启用的业务数据库 |
| HTTP Client | WebClient | Agent 调用商品 API、调用千问 API |
| 大模型 | 阿里千问 DashScope OpenAI 兼容接口 | Agent 意图识别和结果总结 |
| 规格管理 | OpenSpec | 记录 demo 能力和 SSM 重构要求 |

当前 `pom.xml` 中已经没有 Spring AI 依赖，Agent 的模型调用是自定义 `QwenModelClient` 直接访问 DashScope OpenAI 兼容接口。

需要注意：当前项目不是 Spring AI 的原生 function calling/tool calling 实现。实际方式是两段式编排：先让千问输出结构化 JSON 意图，再由 Java 代码根据 `action` 分支调用本地工具方法，工具方法底层通过 HTTP 调用商品 API。

## 4. 代码模块结构

```text
src/main/java/com/example/demo
├── DemoApplication.java
├── product
│   ├── controller      商品 REST 接口
│   ├── service         商品业务接口
│   ├── service/impl    商品业务实现
│   ├── mapper          MyBatis Mapper 接口
│   ├── entity          数据库实体和枚举
│   ├── dto             HTTP 请求/响应 DTO
│   └── exception       商品异常
└── agent
    ├── api             Agent REST / SSE 接口
    ├── api/dto         Agent 请求、响应、流式事件 DTO
    ├── core            Agent 编排、对话记录、结果对象
    ├── tools           商品工具封装
    ├── client          商品服务 HTTP 客户端
    ├── client/dto      商品服务客户端 DTO
    ├── model           千问模型客户端和结构化动作
    └── config          Agent、商品服务、千问、WebClient 配置
```

商品模块采用标准 SSM 分层：

```text
Controller -> Service -> Mapper -> Database
```

Agent 模块采用独立分层：

```text
AgentController -> ProductAgentService -> ProductTools -> ProductServiceClient -> 商品 HTTP API
```

## 5. 配置设计

主要配置位于 `src/main/resources/application.properties`。

```properties
server.port=8080

spring.datasource.url=jdbc:mysql://localhost:3306/demo?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
spring.datasource.username=root
spring.datasource.password=1234
spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver

spring.sql.init.mode=always
spring.sql.init.encoding=UTF-8

mybatis.mapper-locations=classpath*:mapper/**/*.xml
mybatis.configuration.map-underscore-to-camel-case=true

demo.product-service.base-url=http://localhost:${server.port}
demo.agent.model-enabled=true
demo.agent.sse-timeout-ms=60000

demo.qwen.api-key=${DASHSCOPE_API_KEY}
demo.qwen.base-url=https://dashscope.aliyuncs.com/compatible-mode/v1
demo.qwen.model=qwen3.6-plus
```

关键点：

- 当前默认连接本地 MySQL 的 `demo` 数据库。
- `spring.sql.init.mode=always` 表示每次启动都会尝试执行 `schema.sql` 和 `data.sql`。
- `demo.product-service.base-url` 当前指向本应用，模拟未来拆成独立商品服务后的 HTTP 调用边界。
- 千问 API Key 不写死在配置文件中，而是通过环境变量 `DASHSCOPE_API_KEY` 注入。

## 6. 数据库设计

当前 demo 只有一张业务表：`product`。

### 6.1 表结构

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| id | BIGINT | 主键，自增 | 商品 ID |
| product_code | VARCHAR(64) | 非空，唯一 | 商品编码，例如 `P1001` |
| name | VARCHAR(128) | 非空 | 商品名称 |
| description | VARCHAR(512) | 可空 | 商品描述 |
| price | DECIMAL(10, 2) | 非空 | 商品价格 |
| stock_quantity | INT | 非空，默认 0 | 库存数量 |
| status | VARCHAR(16) | 非空，默认 `OFF_SHELF` | 商品上下架状态 |
| created_at | TIMESTAMP | 非空，默认当前时间 | 创建时间 |
| updated_at | TIMESTAMP | 非空，默认当前时间 | 更新时间 |

### 6.2 初始化数据

`data.sql` 会初始化三条演示商品：

| 编码 | 名称 | 状态 | 用途 |
| --- | --- | --- | --- |
| P1001 | 演示手机 | ON_SHELF | 查询和修改演示 |
| P1002 | 演示耳机 | OFF_SHELF | 上下架演示 |
| P1003 | 演示键盘 | ON_SHELF | 列表查询演示 |

初始化 SQL 使用 `WHERE NOT EXISTS`，避免重复插入同一个商品编码。

## 7. 持久层设计

持久层由 `ProductMapper` 和 `ProductMapper.xml` 组成。

| 方法 | SQL 行为 | 用途 |
| --- | --- | --- |
| `search` | 条件查询 + 分页 | 查询商品列表 |
| `count` | 条件计数 | 返回列表总数 |
| `findById` | 按 id 查询 | 查询详情、修改前校验 |
| `update` | 更新名称、描述、价格、库存 | 商品修改 |
| `updateStatus` | 更新上下架状态 | 商品上架/下架 |

查询条件：

- `keyword`：模糊匹配商品名称和商品编码。
- `productCode`：精确匹配商品编码。
- `status`：精确匹配 `ON_SHELF` 或 `OFF_SHELF`。
- 结果按 `id DESC` 排序。
- 使用 `LIMIT` 和 `OFFSET` 分页。

## 8. 商品接口设计

商品接口统一前缀：`/api/products`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/products` | 查询商品列表 |
| GET | `/api/products/{id}` | 查询商品详情 |
| PUT | `/api/products/{id}` | 修改商品 |
| POST | `/api/products/{id}/list` | 上架商品 |
| POST | `/api/products/{id}/delist` | 下架商品 |

### 8.1 查询商品列表

请求：

```http
GET /api/products?keyword=手机&productCode=P1001&status=ON_SHELF&page=1&size=20
```

参数：

| 参数 | 必填 | 说明 |
| --- | --- | --- |
| keyword | 否 | 商品名/商品编码模糊搜索 |
| productCode | 否 | 商品编码精确查询 |
| status | 否 | `ON_SHELF` 或 `OFF_SHELF` |
| page | 否 | 页码，默认 1 |
| size | 否 | 每页数量，默认 20，最大 100 |

响应结构：

```json
{
  "items": [],
  "page": 1,
  "size": 20,
  "total": 0
}
```

### 8.2 查询商品详情

```http
GET /api/products/1
```

如果商品不存在，返回 HTTP 404：

```json
{
  "message": "商品不存在: 1"
}
```

### 8.3 修改商品

```http
PUT /api/products/1
Content-Type: application/json

{
  "name": "演示手机",
  "description": "更新后的商品描述",
  "price": 2199.00,
  "stockQuantity": 88
}
```

校验规则：

- `name` 必填，最长 128。
- `description` 最长 512。
- `price` 必填，最小 0.01。
- `stockQuantity` 必填，最小 0。

### 8.4 上架和下架

```http
POST /api/products/2/list
POST /api/products/1/delist
```

上架会把状态改为 `ON_SHELF`，下架会把状态改为 `OFF_SHELF`。

## 9. 商品业务逻辑设计

核心业务类是 `ProductServiceImpl`。

### 9.1 查询流程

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
    D-->>M: 商品列表
    S->>M: count(...)
    M->>D: SELECT COUNT(*)
    S->>S: Entity -> ProductResponse
    S-->>C: ProductListResponse
```

### 9.2 修改流程

```mermaid
sequenceDiagram
    participant C as ProductController
    participant S as ProductServiceImpl
    participant M as ProductMapper
    participant D as MySQL

    C->>S: update(id, request)
    S->>M: findById(id)
    alt 商品不存在
        S-->>C: ProductNotFoundException -> 404
    else 商品存在
        S->>M: update(...)
        M->>D: UPDATE product
        S->>M: findById(id)
        S-->>C: ProductResponse
    end
```

### 9.3 上下架流程

上架和下架复用 `updateStatus`：

```text
list(id)   -> updateStatus(id, ON_SHELF)
delist(id) -> updateStatus(id, OFF_SHELF)
```

这两个方法都在事务内执行，都会先检查商品存在，再更新状态，再读取最新商品返回。

## 10. Agent 接口设计

Agent 接口统一前缀：`/api/agent`。

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/agent/chat` | 普通非流式对话 |
| POST | `/api/agent/chat/stream` | SSE 流式对话 |

### 10.1 非流式接口

请求：

```http
POST /api/agent/chat
Content-Type: application/json

{
  "conversationId": "demo-001",
  "message": "帮我查询上架的商品"
}
```

响应：

```json
{
  "conversationId": "demo-001",
  "answer": "..."
}
```

如果请求没有传 `conversationId`，接口会生成一个 UUID 返回。

### 10.2 SSE 流式接口

请求：

```http
POST /api/agent/chat/stream
Content-Type: application/json
Accept: text/event-stream

{
  "conversationId": "demo-001",
  "message": "帮我查询上架的商品"
}
```

事件类型：

| event | data | 说明 |
| --- | --- | --- |
| message | `{ "delta": "..." }` | 过程消息 |
| tool_call | `{ "tool": "...", "arguments": {...} }` | 工具调用信息 |
| done | `{ "answer": "..." }` | 最终答案 |
| error | `{ "message": "..." }` | 错误信息 |

注意：当前 SSE 是“步骤级流式”，不是模型 token 级真流式。服务端先执行 Agent 流程，得到事件列表后逐条发送。

## 11. Agent 业务设计

核心类：`ProductAgentService`。

### 11.1 Agent 主流程

```mermaid
sequenceDiagram
    participant U as User
    participant A as AgentController
    participant Core as ProductAgentService
    participant Q as QwenModelClient
    participant Act as QwenAction
    participant T as ProductTools
    participant PC as ProductServiceClient
    participant P as ProductController

    U->>A: /api/agent/chat
    A->>Core: chat(request)
    Core->>Core: 记录 user 消息
    alt model-enabled=true
        Core->>Q: classifyProductAction(message)
        Q-->>Act: 解析为结构化 JSON
        Act-->>Core: action + 参数
    else model-enabled=false
        Core->>Core: 本地规则识别意图
    end
    Core->>Core: switch(actionName) 选择工具
    Core->>T: 调用 query/get/update/list/delist 工具
    T->>PC: 调用 ProductServiceClient
    PC->>P: HTTP 调用 /api/products/**
    P-->>PC: 商品结果
    PC-->>T: ProductResponse/ProductListResponse
    T-->>Core: 工具结果
    alt model-enabled=true
        Core->>Q: summarizeToolResult(message, toolResult)
        Q-->>Core: 中文总结
    else model-enabled=false
        Core->>Core: 本地格式化总结
    end
    Core->>Core: 记录 assistant 消息
    Core-->>A: AgentRunResult
    A-->>U: answer
```

从处理顺序看，LLM 并不直接调用工具，也不直接访问商品服务。当前实现是：

```text
用户消息
  -> AgentController
  -> ProductAgentService
  -> QwenModelClient.classifyProductAction()
  -> 得到结构化 QwenAction
  -> ProductAgentService 根据 action 选择工具
  -> ProductTools 调用 ProductServiceClient
  -> ProductServiceClient 通过 HTTP 调用 /api/products/**
  -> 商品服务执行 SSM 业务逻辑
  -> 返回工具结果
  -> QwenModelClient.summarizeToolResult()
  -> 返回最终中文答案
```

也就是说，意图识别之后才进入工具调用；工具调用底层用的是 HTTP。当前 HTTP 调用发生在 `ProductServiceClient`，它通过 `WebClient` 请求商品服务接口，例如：

| Agent 动作 | 工具方法 | HTTP 调用 |
| --- | --- | --- |
| `query_products` | `ProductTools.queryProducts` | `GET /api/products` |
| `get_product` | `ProductTools.getProduct` | `GET /api/products/{id}` |
| `update_product` | `ProductTools.updateProduct` | `PUT /api/products/{id}` |
| `list_product` | `ProductTools.listProduct` | `POST /api/products/{id}/list` |
| `delist_product` | `ProductTools.delistProduct` | `POST /api/products/{id}/delist` |

和标准 Spring AI 工具调用的区别是：当前不是把工具 schema 注册给模型、由模型返回 tool call，再由框架回调工具；而是项目自己约定 `QwenAction` JSON 格式，自己解析，自己在 `ProductAgentService.executeAction` 里分发到 `ProductTools`。这更适合当前 demo 快速验证，但自动化程度和通用性弱于标准工具调用框架。

### 11.2 千问意图识别

`QwenModelClient.classifyProductAction` 会要求模型只返回 JSON。支持的 action：

| action | 说明 |
| --- | --- |
| query_products | 查询商品列表 |
| get_product | 查询商品详情 |
| update_product | 修改商品 |
| list_product | 上架商品 |
| delist_product | 下架商品 |
| unsupported | 非商品管理请求 |

结构化字段：

```text
action, id, productCode, keyword, status, name, description, price, stockQuantity
```

Agent 拿到 `QwenAction` 后，不让模型直接改数据库，而是进入本地确定性工具流程。

### 11.3 工具调用设计

工具层是 `ProductTools`，提供：

| 工具方法 | 调用的商品 API |
| --- | --- |
| queryProducts | `GET /api/products` |
| getProduct | `GET /api/products/{id}` |
| updateProduct | `PUT /api/products/{id}` |
| listProduct | `POST /api/products/{id}/list` |
| delistProduct | `POST /api/products/{id}/delist` |

这个设计的重点是隔离边界：Agent 不知道商品数据库和 Mapper，只知道商品 HTTP API。

### 11.4 写操作保护

写操作包括修改、上架、下架。当前规则：

- 必须能解析出商品 `id` 或 `productCode`。
- 如果只有 `productCode`，Agent 会先调用查询接口找到商品 id。
- 如果无法确定商品身份，返回提示：`写操作需要明确的商品 id 或商品编码，例如：上架商品 P1002。`
- 修改商品时，如果模型只提取到部分字段，服务会先读取当前商品，再用当前值补齐缺失字段，避免把字段更新成空。

## 12. Gateway 设计

当前项目没有实际启动 Spring Cloud Gateway，但 `docs/gateway-demo.md` 给出了未来拆分后的路由建议：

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

SSE 路由需要注意：Gateway 或前置代理不能缓冲 `text/event-stream`，否则前端无法持续收到 `message`、`tool_call`、`done` 事件。

## 13. 当前设计优点

- 单体部署，启动简单，适合 demo 快速验证。
- 商品模块已采用 SSM 分层，职责清晰。
- 数据库设计极简，只有一张商品表，符合当前业务目标。
- Agent 与商品服务通过 HTTP API 解耦，为后续拆分微服务保留边界。
- 大模型只做意图识别和总结，实际业务动作由本地工具执行，降低模型幻觉直接影响业务数据的风险。
- 保留 `model-enabled=false` 的本地规则兜底模式，便于没有模型 API 时演示主流程。

## 14. 当前限制和后续优化点

| 类型 | 当前情况 | 建议 |
| --- | --- | --- |
| Spring AI | 当前未使用 Spring AI，OpenSpec 名称中仍有 `spring-ai-agent-demo` 历史命名 | 如果后续坚持 Spring AI，可重新引入；否则建议重命名 spec，避免误解 |
| 会话记忆 | `AgentConversationService` 只内存记录，没有传给千问 | 如果要多轮对话，需要把历史消息拼入模型请求 |
| SSE | 当前是步骤级事件流，不是 token 级流式 | 后续可接入模型 stream API，实现 token 级输出 |
| 工具 DTO | `agent.tools.dto` 下 DTO 当前未被主链路使用 | 可清理，或在接入标准工具框架时复用 |
| AgentPromptFactory | 当前未被主链路使用 | 可删除，或统一接入千问 prompt 构造 |
| 测试覆盖 | 目前只有 Spring Context 启动测试 | 建议增加 Controller、Service、Mapper、Agent 编排测试 |
| SQL 初始化 | `spring.sql.init.mode=always` 每次启动都执行初始化 | demo 可接受，正式环境建议区分 profile |
| 商品修改 | 修改接口要求提交完整字段 | 后续可扩展 PATCH 或部分字段更新 |
| 安全控制 | 当前没有鉴权、审计、操作确认 | 真实业务需要鉴权、权限校验、写操作确认和审计日志 |

## 15. 本地运行和验证路径

前提：

- 本地 MySQL 已创建 `demo` 数据库。
- `application.properties` 中数据库用户名密码可用。
- 如果 `demo.agent.model-enabled=true`，需要设置环境变量 `DASHSCOPE_API_KEY`。

启动：

```powershell
mvn spring-boot:run
```

常用验证接口：

```http
GET  http://localhost:8080/api/products?status=ON_SHELF
GET  http://localhost:8080/api/products/1
PUT  http://localhost:8080/api/products/1
POST http://localhost:8080/api/products/2/list
POST http://localhost:8080/api/products/1/delist
POST http://localhost:8080/api/agent/chat
POST http://localhost:8080/api/agent/chat/stream
```

完整示例可参考 `docs/demo-requests.http`。

## 16. 结论

当前项目已经形成一个清晰的 Agent 商品 demo：

- 商品服务负责稳定、确定性的商品业务能力。
- Agent 服务负责自然语言入口、意图识别、工具编排和结果总结。
- 数据库保持单表极简设计。
- Agent 与商品服务通过 HTTP API 解耦，具备后续拆分到 Spring Cloud Gateway + 独立微服务的基础。

如果目标是快速演示，这个结构已经足够；如果目标是向真实业务系统演进，下一步重点应放在测试覆盖、多轮对话上下文、鉴权审计、真实 SSE 流式输出和微服务拆分配置上。
