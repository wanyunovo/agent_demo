## ADDED Requirements

### Requirement: Agent 服务提供对话和流式接口
Agent 服务 SHALL 提供普通 HTTP 对话接口和 SSE 流式接口，并且这些接口 SHALL 能通过现有 Spring Cloud Gateway 路由访问。

#### Scenario: 普通对话请求返回最终答案
- **WHEN** 前端通过 Gateway 发送商品相关用户消息
- **THEN** Agent 服务在完成必要工具调用后返回最终答案

#### Scenario: 流式请求返回增量事件
- **WHEN** 前端向流式接口发送商品相关用户消息
- **THEN** Agent 服务持续发送模型输出和工具调用进度 SSE 事件，直到处理完成

### Requirement: Agent 工具封装商品服务 API
Agent 服务 SHALL 定义 Spring AI 工具，用于查询商品、修改商品、上架商品、下架商品，并且每个工具 SHALL 通过 HTTP 调用商品服务。

#### Scenario: 选择商品查询工具
- **WHEN** 用户要求查找或查看商品
- **THEN** Agent 调用商品查询工具，并总结返回的商品数据

#### Scenario: 选择商品修改工具
- **WHEN** 用户要求修改商品字段
- **THEN** Agent 使用经过校验的结构化参数调用商品修改工具

#### Scenario: 选择上下架工具
- **WHEN** 用户要求上架或下架商品
- **THEN** Agent 调用对应的上下架工具，并报告更新后的商品状态

### Requirement: Agent 模块设计分离 API、编排、工具和客户端
Agent 服务 SHALL 将 Controller 接口、Agent 编排、Spring AI 工具定义、商品服务 HTTP 客户端、DTO、配置拆分到独立模块或包中。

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
