## Context

当前 `service-agent` 的 `/api/agent/chat/stream` 使用 Spring MVC `SseEmitter` 返回 SSE，但 `AgentController` 会先调用 `ProductAgentService.chat()` 得到完整 `AgentRunResult`，再循环发送其中的事件。因此它实际是步骤级事件流：先发“正在识别意图”、`tool_call`，最后一次性发送 `done`，并没有实时转发大模型生成文本。

现有千问接入使用 DashScope OpenAI 兼容接口：`https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions`。该接口支持 `stream: true`，返回 OpenAI 风格的 `chat.completion.chunk` SSE 数据，其中回答增量位于 `choices[0].delta.content`。

## Goals / Non-Goals

**Goals:**

- 让 `/api/agent/chat/stream` 在工具调用完成后的最终回答阶段实时输出模型增量文本。
- 保留现有步骤事件，前端仍能看到意图识别、工具调用、结束和错误事件。
- 普通 `/api/agent/chat` 继续返回完整最终答案。
- 不新增模型供应商配置，继续复用现有千问 API Key、Base URL 和模型名。

**Non-Goals:**

- 不在本次变更中引入完整 Spring AI Agent 框架、标准 function calling、MCP、RAG 或上下文记忆。
- 不改造商品服务接口和 OpenFeign 商品调用链路。
- 不强制前端改变 SSE 协议，只扩展 `message` 事件的语义。

## Decisions

### Decision 1: 保留现有 SSE 事件类型，扩展 `message` 为文本增量

继续使用现有 `message`、`tool_call`、`done`、`error` 事件类型。步骤说明仍通过 `message` 发送；模型增量文本也通过 `message` 发送，字段仍为 `{"delta":"..."}`。`done` 事件携带最终完整答案。

原因：当前 Apifox 和前端只需要按事件类型展示，复用 `message` 可以最小化协议变化。若新增 `token` 事件，前端需要额外适配。

### Decision 2: Controller 通过回调式执行边处理边发送

新增面向 SSE 的服务方法，例如 `streamChat(request, eventConsumer)`。Controller 创建 `SseEmitter` 后把发送逻辑作为 consumer 传入，Service 在每个步骤产生时立即回调发送，而不是返回完整事件列表后再发送。

原因：实时打字效果要求模型 chunk 到达时立即写入 HTTP 响应；返回 `List<AgentStreamEvent>` 的设计天然会等处理结束。

### Decision 3: 千问意图识别仍使用非流式，最终总结使用流式

意图识别阶段需要稳定 JSON，继续使用当前非流式 `chat()`。工具执行完成后，最终总结调用新增的流式方法，例如 `streamSummarizeToolResult(userMessage, toolResult, tokenConsumer)`。

原因：意图识别输出是结构化 JSON，流式解析收益不大且会增加错误处理复杂度；用户真正感知的是最终自然语言回答的实时输出。

### Decision 4: 本地规则兜底不伪造 token 流

当 `demo.agent.model-enabled=false` 时，系统继续使用规则兜底，返回步骤事件和最终 `done`。可选地把规则回答作为单个 `message` 事件发送，但不模拟逐字延迟。

原因：流式输出能力来自真实模型 chunk；人为 sleep 拆字会污染测试结果，也无法验证真实模型链路。

## Risks / Trade-offs

- 模型流式请求中途失败 -> 已发送的增量文本无法回滚；通过 `error` 事件报告失败，并避免发送误导性的 `done`。
- Apifox 自动合并视图可能看起来不像逐字刷新 -> 使用时间线或分条展示查看每个 `message` chunk。
- 模型输出 chunk 过细导致事件太多 -> 首版直接透传；后续可增加小缓冲策略，例如按 20-50 字或固定时间窗口合并。
- Controller 使用 `SseEmitter` 异步线程发送 -> 需要保证异常时调用 `completeWithError` 或发送 `error` 后 `complete`。

## Migration Plan

1. 增加 `QwenModelClient` 流式 Chat Completions 调用。
2. 增加 `ProductAgentService` 的 SSE 流式执行方法，保持普通 chat 方法不变。
3. 调整 `AgentController.stream()`，让它在后台线程中边执行边发送。
4. 更新文档和测试用例，说明 `message` 事件会同时包含步骤提示和模型增量文本。

回滚时可以恢复为旧的 `chat()` 后循环发送 `events()`，不影响商品服务和普通 chat 接口。
