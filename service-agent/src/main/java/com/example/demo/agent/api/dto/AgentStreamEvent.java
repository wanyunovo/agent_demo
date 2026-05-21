package com.example.demo.agent.api.dto;

public record AgentStreamEvent(
        String event,
        Object data
) {
    public static AgentStreamEvent message(String delta) {
        return new AgentStreamEvent("message", new Delta(delta));
    }

    public static AgentStreamEvent toolCall(String tool, Object arguments) {
        return new AgentStreamEvent("tool_call", new ToolCall(tool, arguments));
    }

    public static AgentStreamEvent done(String answer) {
        return new AgentStreamEvent("done", new Answer(answer));
    }

    public static AgentStreamEvent error(String message) {
        return new AgentStreamEvent("error", new ErrorMessage(message));
    }

    public record Delta(String delta) {
    }

    public record ToolCall(String tool, Object arguments) {
    }

    public record Answer(String answer) {
    }

    public record ErrorMessage(String message) {
    }
}
