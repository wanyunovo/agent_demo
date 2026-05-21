## Why

当前 `/api/agent/chat/stream` 返回的是步骤级事件流，只在意图识别、工具调用、完成等阶段推送事件，用户看到的最终回答仍然是一次性返回。为了让前端对话框呈现“大模型实时打字”的体验，需要把最终回答改为模型生成过程中的增量文本流。

千问 `qwen3.6-plus` 在阿里云百炼 OpenAI 兼容接口中支持流式输出；现有 API Key、Base URL 和模型配置可以继续使用，不需要申请新的流式专用模型。

## What Changes

- 将 Agent SSE 接口从仅步骤级事件流升级为“步骤事件 + 模型 token 增量事件”的混合流。
- 在工具调用完成后，调用千问流式 Chat Completions，实时读取 `delta.content` 并转发为 SSE `message` 事件。
- 保留 `tool_call`、`done`、`error` 等已有事件类型，避免破坏 Apifox 和前端现有调试方式。
- 普通 `/api/agent/chat` 仍返回最终完整答案，不要求改为流式。
- 本地规则兜底模式仍可运行；在未开启真实模型时，可继续返回步骤级事件和最终 `done`。

## Capabilities

### New Capabilities

无。

### Modified Capabilities

- `spring-ai-agent-demo`: Agent SSE 接口需要支持模型回答内容的增量文本输出，而不只是步骤级状态事件。

## Impact

- `service-agent`：
  - `QwenModelClient` 增加流式调用能力，使用 `stream: true` 消费千问 OpenAI 兼容 SSE chunk。
  - `ProductAgentService` 在工具调用后支持把模型总结内容作为增量事件发送。
  - `AgentController` 的 SSE 发送逻辑需要能边生成边推送，而不是先拿到完整 `AgentRunResult` 后循环发送。
- 接口：
  - `POST /api/agent/chat/stream` 仍为 `text/event-stream`。
  - `message` 事件中的 `delta` 从“步骤说明”扩展为“步骤说明或模型增量文本”。
  - `done` 事件仍携带最终完整答案。
- 配置：
  - 继续使用 `demo.agent.model-enabled=true`、`demo.qwen.base-url`、`demo.qwen.model=qwen3.6-plus` 和 `DASHSCOPE_API_KEY`。
  - 不需要新增大模型申请；只要当前 API Key 对 `qwen3.6-plus` 有调用权限即可。
