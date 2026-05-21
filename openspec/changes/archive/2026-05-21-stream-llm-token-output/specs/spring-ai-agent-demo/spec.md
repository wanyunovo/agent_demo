## MODIFIED Requirements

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
