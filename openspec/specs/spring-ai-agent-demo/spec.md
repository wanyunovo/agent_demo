## Purpose
定义 Agent 服务的对话接口、流式接口、商品工具调用机制，以及 Agent 与商品服务之间的微服务边界。

## Requirements

### Requirement: Agent 服务提供对话和流式接口
Agent 服务 SHALL 提供普通 HTTP 对话接口和 SSE 流式接口，并且这些接口 SHALL 能通过现有 Spring Cloud Gateway 路由访问。SSE 流式接口 SHALL 在工具调用完成后实时输出大模型生成的回答增量，而不是只在处理完成后一次性返回最终答案。

#### Scenario: 普通对话请求返回最终答案
- **WHEN** 前端通过 Gateway 发送商品相关用户消息
- **THEN** Agent 服务在完成必要工具调用后返回最终答案

#### Scenario: 流式请求返回步骤事件
- **WHEN** 前端向流式接口发送商品相关用户消息
- **THEN** Agent 服务发送意图识别、工具调用、完成或错误等 SSE 事件，直到处理完成

#### Scenario: 流式请求实时返回模型文本增量
- **WHEN** Agent 已完成必要工具调用并调用千问生成最终回答
- **THEN** Agent 服务将千问流式响应中的文本增量实时转发为 SSE `message` 事件

#### Scenario: 流式请求结束时返回完整答案
- **WHEN** 千问流式回答结束
- **THEN** Agent 服务发送 `done` 事件，并在事件数据中包含拼接后的完整最终答案

#### Scenario: 未开启真实模型时保持可用
- **WHEN** `demo.agent.model-enabled=false` 且前端调用流式接口
- **THEN** Agent 服务仍返回步骤级 SSE 事件和最终 `done` 事件，不要求模拟逐字流式输出

### Requirement: Agent 工具封装商品服务 API
Agent 服务 SHALL 定义商品工具，用于查询商品、修改商品、上架商品、下架商品，并且每个工具 SHALL 通过 OpenFeign HTTP 客户端调用 `service-product` 商品服务。

#### Scenario: 选择商品查询工具
- **WHEN** 用户要求查找或查看商品
- **THEN** Agent 调用商品查询工具，并通过 OpenFeign 调用 `service-product` 后总结返回的商品数据

#### Scenario: 选择商品修改工具
- **WHEN** 用户要求修改商品字段
- **THEN** Agent 使用经过校验的结构化参数调用商品修改工具，并通过 OpenFeign 调用 `service-product` 的商品修改接口

#### Scenario: 选择上下架工具
- **WHEN** 用户要求上架或下架商品
- **THEN** Agent 调用对应的上下架工具，并通过 OpenFeign 调用 `service-product` 后报告更新后的商品状态

### Requirement: Agent 模块设计分离 API、编排、工具和客户端
Agent 服务 SHALL 将 Controller 接口、Agent 编排、商品工具定义、商品服务 OpenFeign 客户端、DTO、配置拆分到独立模块或包中。

#### Scenario: 工具客户端调用失败
- **WHEN** 商品服务返回错误或不可用
- **THEN** Agent 返回清晰的失败说明，并且不暴露内部堆栈信息

#### Scenario: 收到非商品请求
- **WHEN** 用户提出超出商品 demo 范围的请求
- **THEN** Agent 说明当前 demo 只支持商品查询、修改、上架、下架

### Requirement: Gateway 路由保留流式行为
Gateway 集成 SHALL 路由 Agent HTTP 和 SSE 接口，并且 SHALL 不缓冲 SSE 响应。

#### Scenario: SSE 通过 Gateway 转发
- **WHEN** 前端通过 Gateway 连接 Agent 流式接口
- **THEN** 前端能够收到 Agent 服务输出的增量 SSE 事件

### Requirement: Agent 服务适配 SSM 商品服务边界
Agent 服务 SHALL 继续通过商品 HTTP API 调用商品能力，不直接依赖 `service-product` 的 Mapper、Entity 或数据库层。

#### Scenario: Agent 查询商品
- **WHEN** Agent 工具需要查询商品
- **THEN** Agent 通过 OpenFeign 商品客户端调用 `service-product` 的 `/api/products`，而不是直接调用 ProductMapper

#### Scenario: Agent 执行商品写操作
- **WHEN** Agent 工具需要修改、上架或下架商品
- **THEN** Agent 通过 OpenFeign 商品客户端调用 `service-product` 商品 HTTP API，并保持工具返回结果与拆分前兼容

### Requirement: Agent 模块保持独立分层
Agent 服务 SHALL 在 `service-agent` 微服务内保持 api、core、tools、client、config、model 分层结构，并避免与 `service-product` 内部 SSM 层产生反向耦合。

#### Scenario: 商品服务内部重构
- **WHEN** `service-product` 内部 Mapper、Entity 或数据库实现发生变化
- **THEN** `service-agent` 无需引用商品 Mapper 或 Entity，只需要保持商品 HTTP API 和客户端 DTO 兼容
