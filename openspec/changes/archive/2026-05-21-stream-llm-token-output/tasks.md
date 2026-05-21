## 1. 千问流式客户端

- [x] 1.1 扩展 `QwenModelClient` 请求模型，支持在 Chat Completions 请求体中传入 `stream: true`。
- [x] 1.2 使用 `WebClient` 以 `text/event-stream` 方式读取千问 OpenAI 兼容流式响应。
- [x] 1.3 解析每个 `data:` chunk 中的 `choices[0].delta.content`，并通过回调输出文本增量。
- [x] 1.4 正确处理 `[DONE]`、空 delta、模型错误响应和 HTTP 异常。
- [x] 1.5 保留现有非流式 `classifyProductAction` 和 `summarizeToolResult` 行为，避免影响普通 chat 接口。

## 2. Agent 流式编排

- [x] 2.1 为 `ProductAgentService` 增加面向 SSE 的流式执行方法，支持边处理边推送事件。
- [x] 2.2 意图识别和工具调用阶段继续推送步骤级 `message` 和 `tool_call` 事件。
- [x] 2.3 工具调用完成后，在真实模型模式下调用千问流式总结，并将文本增量推送为 `message` 事件。
- [x] 2.4 拼接所有模型增量文本，流结束后发送携带完整答案的 `done` 事件。
- [x] 2.5 在 `demo.agent.model-enabled=false` 时保留规则兜底流式行为，返回步骤事件和最终 `done`。

## 3. Controller 与 SSE 发送

- [x] 3.1 调整 `AgentController.stream()`，让后台任务调用新的流式编排方法，而不是先拿完整 `AgentRunResult`。
- [x] 3.2 保持 SSE 事件名称和 JSON payload 与现有 Apifox 调试方式兼容。
- [x] 3.3 发生异常时发送 `error` 事件并结束 `SseEmitter`，避免连接挂起。
- [x] 3.4 确认 `demo.agent.sse-timeout-ms` 继续控制 SSE 超时时间。

## 4. 测试与文档

- [x] 4.1 为千问流式 chunk 解析增加单元测试或可验证的解析测试。
- [x] 4.2 为 `ProductAgentService` 流式路径增加测试，验证 `message` 增量和 `done` 完整答案。
- [x] 4.3 更新 `docs/project-architecture-analysis.md`，说明 SSE 已从步骤级事件流升级为步骤事件加模型文本增量流。
- [x] 4.4 更新 `docs/demo-requests.http` 或调试说明，标注 Apifox 应在时间线/分条展示中查看连续 `message` 事件。
- [x] 4.5 运行 `mvn test`，确保两个模块测试通过。
